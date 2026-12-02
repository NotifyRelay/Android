package notifyrelay.data.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomWarnings
import notifyrelay.data.database.entity.SuperIslandHistoryEntity
import notifyrelay.data.database.entity.SuperIslandHistoryImageEntity

data class SuperIslandPackageCount(
    val packageName: String,
    val count: Int,
    val latestTime: Long,
)

/**
 * 超级岛历史记录DAO
 * 定义超级岛历史记录的数据库操作
 */
@Dao
interface SuperIslandHistoryDao {
    /**
     * 获取所有超级岛历史记录
     */
    @Query("SELECT * FROM super_island_history ORDER BY id DESC")
    suspend fun getAllHistory(): List<SuperIslandHistoryEntity>

    /**
     * 根据特征ID获取最新的历史记录
     */
    @Query("SELECT * FROM super_island_history WHERE featureId = :featureId ORDER BY id DESC LIMIT 1")
    suspend fun getLatestByFeatureId(featureId: String): SuperIslandHistoryEntity?

    /**
     * 根据特征ID删除所有历史记录
     */
    @Query("DELETE FROM super_island_history WHERE featureId = :featureId")
    suspend fun deleteByFeatureId(featureId: String)

    /**
     * 根据特征ID和内容更新记录（如果存在相同特征ID和内容的记录则更新，否则插入）
     * 注意：相同特征ID但内容不同的记录会被保留
     */
    suspend fun upsertByFeatureAndContent(history: SuperIslandHistoryEntity) {
        // 这里不实现UPSERT，因为我们希望保留相同特征ID但内容不同的记录
        // 实际的去重逻辑在应用层实现
        insert(history)
    }

    /**
     * 获取每个特征ID对应的最新一条记录
     */
    @Query("SELECT * FROM super_island_history WHERE id IN (SELECT MAX(id) FROM super_island_history GROUP BY featureId) ORDER BY id DESC")
    suspend fun getLatestByDistinctFeatureId(): List<SuperIslandHistoryEntity>

    /**
     * 取与给定内容完全相同的既有历史条目的 id。
     *
     * 内容口径为「来源设备 + 包名 + 特征 ID + 标题 + 正文 + 参数」；时间与 id 不参与比较。
     * 天气预警这类周期性重发的岛只有特征 ID 固定、内容也几乎不变，靠本查询识别出可复用的旧行。
     *
     * @param sourceDeviceUuid 来源设备 UUID。
     * @param originalPackage 原始包名。
     * @param mappedPackage 映射后包名。
     * @param featureId 特征 ID。
     * @param title 标题。
     * @param text 正文。
     * @param paramV2Raw 参数原文。
     * @returns 既有条目的 id；没有相同内容时返回 null。
     */
    @Query(
        """
        SELECT id FROM super_island_history
        WHERE sourceDeviceUuid IS :sourceDeviceUuid
          AND originalPackage IS :originalPackage
          AND mappedPackage IS :mappedPackage
          AND featureId IS :featureId
          AND title IS :title
          AND text IS :text
          AND paramV2Raw IS :paramV2Raw
        ORDER BY id DESC
        LIMIT 1
        """,
    )
    suspend fun findIdByContent(
        sourceDeviceUuid: String?,
        originalPackage: String?,
        mappedPackage: String?,
        featureId: String?,
        title: String?,
        text: String?,
        paramV2Raw: String?,
    ): Long?

    /**
     * 插入超级岛历史记录（冲突时替换）
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(history: List<SuperIslandHistoryEntity>)

    /**
     * 插入单条超级岛历史记录（冲突时替换）
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(history: SuperIslandHistoryEntity)

    /**
     * 清空所有超级岛历史记录
     */
    @Query("DELETE FROM super_island_history")
    suspend fun clearAll()

    /**
     * 获取最新的N条超级岛历史记录
     */
    @Query("SELECT * FROM super_island_history ORDER BY id DESC LIMIT :limit")
    suspend fun getLatestHistory(limit: Int): List<SuperIslandHistoryEntity>

    /**
     * 获取指定 id 的完整记录（包含 rawPayload），按需加载大字段
     */
    @Query("SELECT * FROM super_island_history WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SuperIslandHistoryEntity?

    /**
     * 仅按 id 获取 rawPayload 字段，便于按需加载大字符串
     */
    @Query("SELECT rawPayload FROM super_island_history WHERE id = :id LIMIT 1")
    suspend fun getRawPayloadById(id: Long): String?

    /**
     * 删除指定数量的旧记录，保留最新的记录
     */
    @Query("DELETE FROM super_island_history WHERE id NOT IN (SELECT id FROM super_island_history ORDER BY id DESC LIMIT :keepCount)")
    suspend fun deleteOldestRecords(keepCount: Int)

    /**
     * 删除单条记录
     */
    @Delete
    suspend fun delete(history: SuperIslandHistoryEntity)

    /**
     * 按ID删除单条记录
     */
    @Query("DELETE FROM super_island_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    /**
     * 获取总记录数
     */
    @Query("SELECT COUNT(*) FROM super_island_history")
    suspend fun getCount(): Int

    /**
     * 取每个分组最新 [perGroupLimit] 条的摘要，同时带出组内总条数与组内序号。
     *
     * 分组键优先 mappedPackage，为空时退到 originalPackage，
     * 两者皆空归入「(未知应用)」。一次查询给出预览条目、组内总数与组内排序，
     * 分组统计与组内分页据此推导，不再逐组取回全部条目。
     *
     * @param perGroupLimit 每个分组最多返回的条数。
     */
    @Query(
        """
        SELECT * FROM (
            SELECT h.id, h.sourceDeviceUuid, h.originalPackage, h.mappedPackage, h.appName, h.title, h.text, h.paramV2Raw, h.featureId,
                   COALESCE(NULLIF(h.mappedPackage, ''), NULLIF(h.originalPackage, ''), '(未知应用)') AS groupPackage,
                   ROW_NUMBER() OVER (
                       PARTITION BY COALESCE(NULLIF(h.mappedPackage, ''), NULLIF(h.originalPackage, ''), '(未知应用)')
                       ORDER BY h.id DESC
                   ) AS rowIndex,
                   COUNT(*) OVER (
                       PARTITION BY COALESCE(NULLIF(h.mappedPackage, ''), NULLIF(h.originalPackage, ''), '(未知应用)')
                   ) AS groupTotal
            FROM super_island_history AS h
        )
        WHERE rowIndex <= :perGroupLimit
        ORDER BY id DESC
        """,
    )
    @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
    suspend fun getPreviewsByGroup(perGroupLimit: Int): List<SuperIslandHistoryEntryPreview>

    /**
     * 按分组取一页摘要条目，组内按 id 倒序。
     *
     * @param groupPackage 分组键，传 null 表示「(未知应用)」组。
     * @param limit 最多返回条数。
     * @param offset 跳过条数。
     */
    @Query(
        """
        SELECT id, sourceDeviceUuid, originalPackage, mappedPackage, appName, title, text, paramV2Raw, featureId
        FROM super_island_history
        WHERE COALESCE(NULLIF(mappedPackage, ''), NULLIF(originalPackage, ''), '(未知应用)') = COALESCE(:groupPackage, '(未知应用)')
        ORDER BY id DESC
        LIMIT :limit OFFSET :offset
        """,
    )
    @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
    suspend fun getGroupEntriesPage(
        groupPackage: String?,
        limit: Int,
        offset: Int,
    ): List<SuperIslandHistoryEntity>

    /**
     * 按分组删除条目。
     *
     * @param groupPackage 分组键，传 null 表示「(未知应用)」组。
     */
    @Query(
        """
        DELETE FROM super_island_history
        WHERE COALESCE(NULLIF(mappedPackage, ''), NULLIF(originalPackage, ''), '(未知应用)') = COALESCE(:groupPackage, '(未知应用)')
        """,
    )
    suspend fun deleteByGroup(groupPackage: String?)

    /** 取单条历史的图片引用。 */
    @Query("SELECT * FROM super_island_history_images WHERE historyId = :historyId")
    suspend fun imagesOf(historyId: Long): List<SuperIslandHistoryImageEntity>

    /** 批量取一组历史的图片引用。 */
    @Query("SELECT * FROM super_island_history_images WHERE historyId IN (:historyIds)")
    suspend fun imagesOf(historyIds: List<Long>): List<SuperIslandHistoryImageEntity>

    /** 写入图片引用（同键覆盖）。 */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertImages(images: List<SuperIslandHistoryImageEntity>)

    /** 删除某条历史的全部图片引用。 */
    @Query("DELETE FROM super_island_history_images WHERE historyId = :historyId")
    suspend fun deleteImagesOf(historyId: Long)
}

/**
 * 分组预览行：历史摘要 + 所属分组内序号与总条数。
 *
 * @param entity 历史摘要本体；`picMap` 由仓储按 id 装配。
 * @param groupPackage 分组键。
 * @param rowIndex 组内序号，从 1 开始按 id 倒序。
 * @param groupTotal 该分组的条目总数。
 */
data class SuperIslandHistoryEntryPreview(
    @Embedded val entity: SuperIslandHistoryEntity,
    val groupPackage: String,
    val rowIndex: Int,
    val groupTotal: Int,
)
