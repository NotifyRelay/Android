package com.xzyht.notifyrelay.feature.notification.superisland.cache

import android.content.Context
import android.database.sqlite.SQLiteException
import android.graphics.Bitmap
import com.xzyht.notifyrelay.base.util.image.ImageUtils
import com.xzyht.notifyrelay.base.util.text.sha256
import com.xzyht.notifyrelay.data.AppPreferences
import com.xzyht.notifyrelay.data.database.entity.SuperIslandHistoryEntity
import com.xzyht.notifyrelay.data.database.history.SuperIslandHistoryStore
import com.xzyht.notifyrelay.data.database.repository.DatabaseRepository
import com.xzyht.notifyrelay.data.prefBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import kotlin.collections.iterator

/**
 * 超级岛图片去重存储（数据库绑定）。
 *
 * 存储策略：
 * - 按内容 hash 做全局去重，图片原文存入数据库；
 * - 使用 packageName + imageKey 绑定当前图片；
 * - 历史记录存储图片ID，加载时再读取图片数据。
 */
object SuperIslandImageStore {
    private const val LEGACY_IMAGE_STORE_FILE = "super_island_images.json"
    private const val MIGRATION_FLAG_KEY = "super_island_image_db_migrated"
    private const val DEFAULT_PACKAGE_NAME = "unknown"

    private val legacyJson = Json { ignoreUnknownKeys = true }
    private val migrationMutex = Mutex()
    private val migrationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var migrationDeferred: Deferred<Unit>? = null

    suspend fun internAll(
        context: Context,
        packageName: String?,
        input: Map<String, String>?,
    ): Map<String, String> {
        if (input.isNullOrEmpty()) return emptyMap()
        ensureMigrated(context)
        val repo = DatabaseRepository.getInstance().superIslandHistoryRepository
        val normalizedPackage = normalizePackageName(packageName)
        val now = System.currentTimeMillis()
        for ((key, value) in input) {
            if (value.isBlank()) continue
            val hash = sha256(value)
            repo.upsertSuperIslandImageBinding(normalizedPackage, key, hash, value, now)
        }
        return input.toMap()
    }

    /** 把图片 id 解析为原文；实现与历史详情共用 [SuperIslandHistoryStore.resolvePicMap]。 */
    suspend fun resolvePicMap(
        context: Context,
        picMap: Map<String, String>?,
    ): Map<String, String> {
        ensureMigrated(context)
        return SuperIslandHistoryStore.resolvePicMap(picMap.orEmpty())
    }

    suspend fun resolveSuspend(
        context: Context?,
        value: String?,
    ): String? {
        val imageId = resolveId(value) ?: return value
        if (imageId <= 0 || context == null) return value
        ensureMigrated(context)
        return DatabaseRepository.getInstance().superIslandImageDao.getImageDataById(imageId) ?: value
    }

    /**
     * 解析图片ID并解码为位图。
     *
     * 取值不是图片ID时按原值解码：data URL 直接解码，http 地址下载后解码。
     *
     * @param value 图片ID或图片原始取值（data URL / http 地址）。
     * @return 解码成功返回位图；取值不可识别或解码失败返回 null。
     */
    suspend fun decodeBitmap(
        context: Context,
        value: String?,
    ): Bitmap? {
        if (value.isNullOrBlank()) return null
        val data =
            try {
                resolveSuspend(context, value) ?: return null
            } catch (_: SQLiteException) {
                value
            }
        return when {
            ImageUtils.isDataUrl(data) -> ImageUtils.decodeDataUrlToBitmap(data)
            data.startsWith("http", ignoreCase = true) -> ImageUtils.loadBitmap(context, data)
            else -> null
        }
    }

    /**
     * 把可能承载「图片ID」的取值解析为 Long。
     *
     * 空串/纯空白/非数字返回 null（调用侧原样返回入参 value）；
     * 数值是否为正由调用侧自行判断，以保持原有 `<= 0` 分支的位置与语义不变。
     *
     * @param value 待解析的原始取值。
     * @return 解析出的 Long；不可解析时为 null。
     */
    private fun resolveId(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        return value.trim().toLongOrNull()
    }

    private fun normalizePackageName(packageName: String?): String {
        val trimmed = packageName?.trim().orEmpty()
        return trimmed.ifBlank { DEFAULT_PACKAGE_NAME }
    }

    private suspend fun ensureMigrated(context: Context) {
        if (AppPreferences.get(prefBoolean(MIGRATION_FLAG_KEY), false)) return

        val deferredToAwait: Deferred<Unit>? =
            migrationMutex.withLock {
                if (AppPreferences.get(prefBoolean(MIGRATION_FLAG_KEY), false)) return@withLock null

                migrationDeferred?.let { return@withLock it }

                migrationScope
                    .async {
                        try {
                            migrateLegacyData(context)
                            AppPreferences.set(prefBoolean(MIGRATION_FLAG_KEY), true)
                        } catch (_: Exception) {
                            migrationMutex.withLock {
                                migrationDeferred = null
                            }
                        }
                    }.also { migrationDeferred = it }
            }

        deferredToAwait?.await()
    }

    private suspend fun migrateLegacyData(context: Context) {
        val legacyImages = readLegacyImageStore(context)
        val assembly = DatabaseRepository.getInstance()
        val repo = assembly.superIslandHistoryRepository
        val now = System.currentTimeMillis()

        for ((hash, data) in legacyImages) {
            if (hash.isBlank() || data.isBlank()) continue
            repo.upsertSuperIslandImage(hash, data, now)
        }

        val historyEntries = assembly.superIslandHistoryDao.getAllHistory()
        for (entry in historyEntries) {
            val oldMap = entry.picMap
            if (oldMap.isEmpty()) continue

            val packageName = resolvePackageName(entry)
            val newMap = mutableMapOf<String, String>()
            for ((key, rawValue) in oldMap) {
                if (rawValue.isBlank()) continue
                val numericId = rawValue.toLongOrNull()
                if (numericId != null && numericId > 0) {
                    newMap[key] = rawValue
                    continue
                }
                val resolved = resolveLegacyValue(rawValue, legacyImages) ?: continue
                val hash = sha256(resolved)
                val imageId = repo.upsertSuperIslandImageBinding(packageName, key, hash, resolved, now)
                if (imageId > 0) {
                    newMap[key] = imageId.toString()
                }
            }

            entry.picMap = newMap
            repo.saveSuperIslandHistory(entry)
        }

        deleteLegacyStoreFile(context)
    }

    private fun resolvePackageName(entry: SuperIslandHistoryEntity): String {
        val mapped = entry.mappedPackage?.trim().orEmpty()
        if (mapped.isNotBlank()) return mapped
        val original = entry.originalPackage?.trim().orEmpty()
        if (original.isNotBlank()) return original
        val appName = entry.appName?.trim().orEmpty()
        return appName.ifBlank { DEFAULT_PACKAGE_NAME }
    }

    private fun resolveLegacyValue(
        value: String,
        legacyImages: Map<String, String>,
    ): String? {
        val trimmed = value.trim()
        return if (trimmed.startsWith("ref:", ignoreCase = true)) {
            val hash = trimmed.substringAfter(":").trim()
            legacyImages[hash]
        } else {
            trimmed
        }
    }

    /**
     * 读取旧图片存储文件。
     *
     * 根对象含 `images` 键时取该键对应的字符串映射，否则把根对象本身按字符串映射读取；
     * 非对象、非原始值或解析失败时返回空映射。
     */
    private fun readLegacyImageStore(context: Context): Map<String, String> {
        val file = File(context.filesDir, LEGACY_IMAGE_STORE_FILE)
        if (!file.exists()) return emptyMap()
        return try {
            val raw = file.readText(Charsets.UTF_8)
            val root = legacyJson.parseToJsonElement(raw) as? JsonObject ?: return emptyMap()
            val target = root["images"] ?: root
            val images = target as? JsonObject ?: return emptyMap()
            images
                .mapNotNull { (key, value) ->
                    val primitive = value as? JsonPrimitive ?: return@mapNotNull null
                    if (primitive is JsonNull) null else key to primitive.content
                }.toMap()
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun deleteLegacyStoreFile(context: Context) {
        try {
            File(context.filesDir, LEGACY_IMAGE_STORE_FILE).delete()
        } catch (_: Exception) {
        }
    }
}
