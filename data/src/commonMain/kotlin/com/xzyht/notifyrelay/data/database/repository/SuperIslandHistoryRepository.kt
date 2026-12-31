package com.xzyht.notifyrelay.data.database.repository

import com.xzyht.notifyrelay.base.util.text.sha256
import com.xzyht.notifyrelay.data.database.dao.SuperIslandHistoryDao
import com.xzyht.notifyrelay.data.database.dao.SuperIslandHistoryEntryPreview
import com.xzyht.notifyrelay.data.database.dao.SuperIslandImageDao
import com.xzyht.notifyrelay.data.database.entity.SuperIslandHistoryEntity
import com.xzyht.notifyrelay.data.database.entity.SuperIslandHistoryImageEntity
import com.xzyht.notifyrelay.data.database.entity.SuperIslandImageBindingEntity
import com.xzyht.notifyrelay.data.database.entity.SuperIslandImageEntity

/**
 * 超级岛历史与图片的跨表编排：读取时装配图片引用，保存时把 picMap 拆成图片关联行并按内容哈希去重，
 * 替换、删除、裁剪与清空历史后回收无主图片。
 *
 * 单表查询与按 id 读取图片原文由 [SuperIslandHistoryDao]、[SuperIslandImageDao] 直接承担。
 */
class SuperIslandHistoryRepository(
    private val historyDao: SuperIslandHistoryDao,
    private val imageDao: SuperIslandImageDao,
) {
    /**
     * 取每个分组最新 [perGroupLimit] 条的摘要，并带出组内总数与组内序号。
     *
     * 分组键优先 mappedPackage，为空时退到 originalPackage，两者皆空归入「(未知应用)」。
     * 图片引用按整批装配，避免逐条查库。
     *
     * @param perGroupLimit 每个分组最多返回的条数。
     */
    suspend fun getSuperIslandHistoryPreviews(perGroupLimit: Int): List<SuperIslandHistoryEntryPreview> {
        val previews = historyDao.getPreviewsByGroup(perGroupLimit)
        if (previews.isEmpty()) return previews
        attachImages(previews.map { it.entity })
        return previews
    }

    /**
     * 取指定分组的分组头部条目并装配图片引用。
     *
     * @param groupPackages 本页分组键集合。
     * @param perGroupLimit 每组头部条数。
     */
    suspend fun getSuperIslandHistoryPreviewsForGroups(
        groupPackages: List<String>,
        perGroupLimit: Int,
    ): List<SuperIslandHistoryEntryPreview> {
        if (groupPackages.isEmpty()) return emptyList()
        val previews = historyDao.getPreviewsForGroups(groupPackages, perGroupLimit)
        if (previews.isEmpty()) return previews
        attachImages(previews.map { it.entity })
        return previews
    }

    /** 返回按分组聚合的分页源（分组行由 Room 生成的分页源提供）。 */
    fun groupRowsPagingSource() = historyDao.getGroupRowsPagingSource()

    /**
     * 按分组取一页摘要条目，组内按 id 倒序；图片引用整批装配。
     *
     * @param groupPackage 分组键，传 null 表示「(未知应用)」组。
     * @param limit 最多返回条数。
     * @param offset 跳过条数。
     */
    suspend fun getSuperIslandHistoryGroupPage(
        groupPackage: String?,
        limit: Int,
        offset: Int,
    ): List<SuperIslandHistoryEntity> = attachImages(historyDao.getGroupEntriesPage(groupPackage, limit, offset))

    /**
     * 按分组删除条目；组内条目关联的图片引用随外键级联删除。
     *
     * @param groupPackage 分组键，传 null 表示「(未知应用)」组。
     */
    suspend fun deleteSuperIslandHistoryByGroup(groupPackage: String?) {
        historyDao.deleteByGroup(groupPackage)
        imageDao.deleteUnreferencedImages()
    }

    /**
     * 把图片关联行装回实体的 [SuperIslandHistoryEntity.picMap]。
     *
     * 关联值是图片行 id；原文留在 `super_island_images`，由调用方按需解析。
     * 一次查询取回整批引用，避免逐条查库。
     *
     * @param entries 已从表读出的历史条目。
     * @returns 填好 `picMap` 的同一批条目。
     */
    private suspend fun attachImages(entries: List<SuperIslandHistoryEntity>): List<SuperIslandHistoryEntity> {
        if (entries.isEmpty()) return entries
        val refs = historyDao.imagesOf(entries.map { it.id })
        if (refs.isEmpty()) return entries
        val byHistory = refs.groupBy { it.historyId }
        for (entry in entries) {
            val rows = byHistory[entry.id] ?: continue
            entry.picMap = rows.associate { it.imageKey to it.imageId.toString() }
        }
        return entries
    }

    /**
     * 用新记录替换一条同内容的既有历史。
     *
     * 历史是事件的时间序列：同内容再次发生时，记录的时刻应当是**最近一次**。
     * 主键即发生时刻，因此不能就地改写旧行，只能删旧行再写新行，让该条目回到列表的当前时间位置。
     * 旧行的图片引用随之清理，避免指向已不存在的历史。
     *
     * @param oldId 被替换的既有条目 id。
     * @param history 待写入的新条目。
     */
    suspend fun replaceSuperIslandHistory(
        oldId: Long,
        history: SuperIslandHistoryEntity,
    ) {
        historyDao.deleteImagesOf(oldId)
        historyDao.deleteById(oldId)
        saveSuperIslandHistory(history)
        // 旧行引用的图片可能已无其他引用，写入完成后回收
        imageDao.deleteUnreferencedImages()
    }

    /**
     * 保存单条超级岛历史记录，并把 [SuperIslandHistoryEntity.picMap] 拆成图片关联行。
     *
     * 图片先按内容去重落 `super_island_images` 再写关联；同键旧关联先清后写，
     * 使保存整条记录的语义与直接覆盖一致。
     */
    suspend fun saveSuperIslandHistory(history: SuperIslandHistoryEntity) {
        historyDao.insert(history)
        historyDao.deleteImagesOf(history.id)
        if (history.picMap.isEmpty()) return
        val now = System.currentTimeMillis()
        val refs = mutableListOf<SuperIslandHistoryImageEntity>()
        for ((key, value) in history.picMap) {
            if (key.isBlank() || value.isBlank()) continue
            val imageId = upsertOrReuseImage(sha256(value), value, now)
            if (imageId > 0) refs.add(SuperIslandHistoryImageEntity(history.id, key, imageId))
        }
        if (refs.isNotEmpty()) historyDao.upsertImages(refs)
    }

    /** 清空所有超级岛历史记录并回收无主图片。 */
    suspend fun clearSuperIslandHistory() {
        historyDao.clearAll()
        imageDao.deleteUnreferencedImages()
    }

    /** 按 id 获取完整的超级岛历史记录（包含 rawPayload），按需调用以避免一次性加载大字段。 */
    suspend fun getSuperIslandHistoryById(id: Long): SuperIslandHistoryEntity? = historyDao.getById(id)?.let { attachImages(listOf(it)).first() }

    /** 删除旧的超级岛历史记录，只保留最新的指定数量记录并回收无主图片。 */
    suspend fun deleteOldSuperIslandHistory(keepCount: Int) {
        historyDao.deleteOldestRecords(keepCount)
        // 被裁掉的历史留下的图片没有其他引用，一并回收
        imageDao.deleteUnreferencedImages()
    }

    /** 按ID删除单条历史记录并回收无主图片。 */
    suspend fun deleteSuperIslandHistoryById(id: Long) {
        historyDao.deleteById(id)
        imageDao.deleteUnreferencedImages()
    }

    private suspend fun upsertOrReuseImage(
        contentHash: String,
        data: String,
        lastUpdated: Long,
    ): Long {
        val existingId = imageDao.getImageIdByHash(contentHash)
        return if (existingId != null) {
            imageDao.touchImage(existingId, lastUpdated)
            existingId
        } else {
            val insertedId =
                imageDao.insertImage(
                    SuperIslandImageEntity(
                        contentHash = contentHash,
                        data = data,
                        lastUpdated = lastUpdated,
                    ),
                )
            if (insertedId == -1L) {
                imageDao.getImageIdByHash(contentHash) ?: -1L
            } else {
                insertedId
            }
        }
    }

    /** 插入或复用图片并更新绑定，返回图片ID。 */
    suspend fun upsertSuperIslandImageBinding(
        packageName: String,
        imageKey: String,
        contentHash: String,
        data: String,
        lastUpdated: Long,
    ): Long {
        val imageId = upsertOrReuseImage(contentHash, data, lastUpdated)

        if (imageId > 0) {
            imageDao.upsertBinding(
                SuperIslandImageBindingEntity(
                    packageName = packageName,
                    imageKey = imageKey,
                    imageId = imageId,
                    lastUpdated = lastUpdated,
                ),
            )
        }

        return imageId
    }

    /** 插入或复用图片（无绑定）并返回图片ID。 */
    suspend fun upsertSuperIslandImage(
        contentHash: String,
        data: String,
        lastUpdated: Long,
    ): Long = upsertOrReuseImage(contentHash, data, lastUpdated)
}
