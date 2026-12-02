package notifyrelay.data.database.history

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import notifyrelay.base.log.Logger
import notifyrelay.data.database.entity.SuperIslandHistoryEntity
import notifyrelay.data.database.repository.DatabaseRepository
import notifyrelay.data.platform.LegacyStoragePort
import notifyrelay.data.platform.LegacyStoragePortRegistry
import notifyrelay.domain.feature.notification.history.SuperIslandHistoryEntry

/**
 * 历史实体转域模型。
 *
 * 图片映射由调用方按自身解析口径传入：详情读取解析为图片原文，列表读取直接使用已装配的引用。
 *
 * @param picMap 图片键到图片数据的映射。
 * @returns 平台无关的历史条目。
 */
fun SuperIslandHistoryEntity.toDomainEntry(picMap: Map<String, String>): SuperIslandHistoryEntry =
    SuperIslandHistoryEntry(
        id = id,
        sourceDeviceUuid = sourceDeviceUuid,
        originalPackage = originalPackage,
        mappedPackage = mappedPackage,
        appName = appName,
        title = title,
        text = text,
        paramV2Raw = paramV2Raw,
        picMap = picMap,
        rawPayload = rawPayload,
        featureId = featureId,
    )

/**
 * 超级岛历史存储：写入、清空与按 id 读取详情。
 *
 * 写入与清空为异步投递（调用方不等待落库）；图片值以数字 id 绑定后入库。
 */
object SuperIslandHistoryStore {
    private const val TAG = "SuperIslandHistoryStore"

    /** 无法归属到具体包名时的分组标签。 */
    const val UNKNOWN_PACKAGE_LABEL = "(未知应用)"
    private const val MAX_ENTRIES = 600
    private const val LEGACY_IMAGE_STORE_FILE = "super_island_images.json"

    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 按 id 读取详情（含图片解析）。 */
    suspend fun loadEntryDetail(id: Long): SuperIslandHistoryEntry? {
        val repo = DatabaseRepository.getInstance()
        val entity =
            try {
                repo.getSuperIslandHistoryById(id)
            } catch (e: IllegalStateException) {
                Logger.w(TAG, "读取超级岛历史详情失败: id=" + id, e)
                null
            }
        return entity?.let { e ->
            val resolvedPicMap = resolvePicMap(e.picMap)
            e.toDomainEntry(resolvedPicMap)
        }
    }

    /**
     * 按分组标签取组内全部条目。
     *
     * 分组标签是界面上的展示键：无包名条目归入 [UNKNOWN_PACKAGE_LABEL]，库中对应分组键为 null。
     * 两个平台的端口都经本方法取组内条目，标签到分组键的换算只在这里做。
     *
     * 与 [loadEntryDetail] 一致，图片引用解析为原文后再返回：库中存的是图片 id，
     * 界面拿到的必须是可直接解码的数据，否则展开分组后图片会显示成一串数字。
     *
     * @param packageLabel 分组标签。
     * @param limit 单组取回的条数上限。
     * @returns 组内条目，按 id 倒序。
     */
    suspend fun loadGroupEntries(
        packageLabel: String,
        limit: Int,
    ): List<SuperIslandHistoryEntry> {
        val groupKey = packageLabel.takeIf { it != UNKNOWN_PACKAGE_LABEL }
        return DatabaseRepository
            .getInstance()
            .getSuperIslandEntriesOfGroup(groupKey, limit)
            .map { it.toDomainEntry(resolvePicMap(it.picMap)) }
    }

    /**
     * 追加一条历史；图片值先绑定为数字 id，写入后裁剪历史条数。
     *
     * **同一次事件只留一条，时刻取最近一次**：事件身份由 [SuperIslandContentFingerprint] 判定，
     * 进度推进、计时误差校准这类重发不产生新历史；命中既有行时删旧行、按本次时刻写新行，
     * 使该条目落到列表的当前时间位置。天气预警这类周期性重发的岛没有这条约束时会把留存额度挤满。
     */
    fun append(
        entry: SuperIslandHistoryEntry,
        onComplete: (() -> Unit)? = null,
    ) {
        scope.launch {
            try {
                val repository = DatabaseRepository.getInstance()
                val entity =
                    SuperIslandHistoryEntity(
                        id = entry.id,
                        sourceDeviceUuid = entry.sourceDeviceUuid,
                        originalPackage = entry.originalPackage,
                        mappedPackage = entry.mappedPackage,
                        appName = entry.appName,
                        title = entry.title,
                        text = entry.text,
                        paramV2Raw = entry.paramV2Raw,
                        rawPayload = entry.rawPayload,
                        featureId = entry.featureId,
                    ).apply {
                        // 图片原文的绑定与去重由仓储在保存时完成，这里只传原值。
                        picMap = entry.picMap
                    }

                // 同一事件已存在时以本次时刻替换：历史是时间的子集，合并后应显示最近一次发生的时间
                val fingerprint =
                    SuperIslandContentFingerprint.of(
                        sourceDeviceUuid = entity.sourceDeviceUuid,
                        originalPackage = entity.originalPackage,
                        mappedPackage = entity.mappedPackage,
                        featureId = entity.featureId,
                        title = entity.title,
                        text = entity.text,
                        paramV2Raw = entity.paramV2Raw,
                    )
                val stored = entity.copy(contentFingerprint = fingerprint)
                val existingId = repository.findSuperIslandHistoryIdByFingerprint(fingerprint)
                if (existingId != null && existingId != stored.id) {
                    repository.replaceSuperIslandHistory(existingId, stored)
                } else {
                    repository.saveSuperIslandHistory(stored)
                }
                repository.deleteOldSuperIslandHistory(MAX_ENTRIES)
                onComplete?.invoke()
            } catch (e: IllegalStateException) {
                Logger.w(TAG, "写入超级岛历史失败: id=" + entry.id, e)
            }
        }
    }

    /** 清空全部历史。 */
    fun clearAll() {
        scope.launch {
            try {
                DatabaseRepository.getInstance().clearSuperIslandHistory()
            } catch (e: IllegalStateException) {
                Logger.w(TAG, "清空超级岛历史失败", e)
            }
        }
    }

    /**
     * 迁移旧版本写在应用私有目录的图片文件。
     *
     * 平台未注入 [LegacyStoragePort] 或不存在旧文件时跳过；
     * 迁移完成标记由调用方写入偏好。
     */
    suspend fun migrateLegacyImages(): Boolean {
        val port = LegacyStoragePortRegistry.current ?: return false
        val raw = port.readFile(LEGACY_IMAGE_STORE_FILE) ?: return false
        val images = parseLegacyImages(raw)
        if (images.isEmpty()) {
            port.deleteFile(LEGACY_IMAGE_STORE_FILE)
            return true
        }
        val repo = DatabaseRepository.getInstance()
        val now = System.currentTimeMillis()
        for ((hash, data) in images) {
            if (hash.isBlank() || data.isBlank()) continue
            repo.upsertSuperIslandImage(hash, data, now)
        }
        port.deleteFile(LEGACY_IMAGE_STORE_FILE)
        return true
    }

    private fun parseLegacyImages(raw: String): Map<String, String> =
        try {
            val root = json.parseToJsonElement(raw) as? JsonObject ?: return emptyMap()
            val source = (root["images"] as? JsonObject) ?: root
            source.entries.associate { (key, value) -> key to value.jsonPrimitive.content }
        } catch (e: IllegalArgumentException) {
            Logger.w(TAG, "旧图片文件解析失败", e)
            emptyMap()
        }

    /** 把 `picMap` 中的数字图片 id 解析为图片原文；非数字或反查失败时保留原值。 */
    suspend fun resolvePicMap(picMap: Map<String, String>): Map<String, String> = resolvePicMap(picMap) { imageId -> DatabaseRepository.getInstance().resolveSuperIslandImageById(imageId) }

    /**
     * 图片 id 反查原文的共享实现。
     *
     * 反查入口由调用方给出：历史、分页源与图片存储读的是同一张绑定表，但取的仓储入口不同。
     *
     * @param picMap 图片键到「图片 id 或原文」的映射。
     * @param lookup 按图片 id 取原文；取不到时返回 null 或空串。
     * @returns 解析后的映射。
     */
    suspend fun resolvePicMap(
        picMap: Map<String, String>,
        lookup: suspend (Long) -> String?,
    ): Map<String, String> {
        if (picMap.isEmpty()) return emptyMap()
        val out = mutableMapOf<String, String>()
        for ((key, value) in picMap) {
            if (value.isBlank()) continue
            val imageId = value.toLongOrNull()
            if (imageId == null || imageId <= 0) {
                out[key] = value
            } else {
                val data = lookup(imageId)
                out[key] = if (!data.isNullOrBlank()) data else value
            }
        }
        return out
    }
}
