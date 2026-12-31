package com.xzyht.notifyrelay.data.database.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomWarnings
import com.xzyht.notifyrelay.data.database.entity.SuperIslandHistoryEntity
import com.xzyht.notifyrelay.data.database.entity.SuperIslandHistoryImageEntity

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
     * 按事件身份查找既有历史。
     *
     * 指纹相同即同一次事件：进度推进、计时误差校准这类重发不产生新历史。
     * 时间与 id 不参与比较。
     *
     * @param contentFingerprint 事件身份指纹。
     * @returns 既有条目的 id；没有同事件的历史时返回 null。
     */
    @Query("SELECT id FROM super_island_history WHERE contentFingerprint = :contentFingerprint ORDER BY id DESC LIMIT 1")
    suspend fun findIdByFingerprint(contentFingerprint: String): Long?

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
     * 获取指定 id 的完整记录（包含 rawPayload），按需加载大字段
     */
    @Query("SELECT * FROM super_island_history WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SuperIslandHistoryEntity?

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
     * 分组列表的分组行分页源：每行一个分组（分组键、组内总数、最新时刻），按最新时刻倒序。
     *
     * 分页（LIMIT/OFFSET）由 Room 生成的 LimitOffsetPagingSource 追加，分组顺序与 `getPreviewsByGroup` 一致。
     */
    @Query(
        """
        SELECT COALESCE(NULLIF(mappedPackage, ''), NULLIF(originalPackage, ''), '(未知应用)') AS groupPackage,
               COUNT(*) AS groupTotal,
               MAX(id) AS latestTime
        FROM super_island_history
        GROUP BY groupPackage
        ORDER BY latestTime DESC
        """,
    )
    @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
    fun getGroupRowsPagingSource(): PagingSource<Int, SuperIslandHistoryGroupRow>

    /**
     * 取指定分组的分组头部条目（每组最新 [perGroupLimit] 条摘要）。
     *
     * 供分页源按页把分组行转换为展示分组，避免全量取回所有分组头部。
     *
     * @param groupPackages 本页的分组键集合。
     * @param perGroupLimit 每组头部条数。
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
            WHERE COALESCE(NULLIF(h.mappedPackage, ''), NULLIF(h.originalPackage, ''), '(未知应用)') IN (:groupPackages)
        )
        WHERE rowIndex <= :perGroupLimit
        ORDER BY id DESC
        """,
    )
    @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
    suspend fun getPreviewsForGroups(
        groupPackages: List<String>,
        perGroupLimit: Int,
    ): List<SuperIslandHistoryEntryPreview>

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

/**
 * 超级岛历史分组行：分组键、组内总数与最新时刻。
 *
 * @param groupPackage 分组键（mappedPackage 优先，退到 originalPackage，皆空归入「(未知应用)」）。
 * @param groupTotal 组内条目总数。
 * @param latestTime 组内最新条目的时刻（即最大 id）。
 */
data class SuperIslandHistoryGroupRow(
    val groupPackage: String,
    val groupTotal: Int,
    val latestTime: Long,
)
