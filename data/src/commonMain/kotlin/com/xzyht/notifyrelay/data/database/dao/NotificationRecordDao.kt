package com.xzyht.notifyrelay.data.database.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.xzyht.notifyrelay.data.database.entity.NotificationRecordEntity

/**
 * 通知记录DAO接口
 * 定义通知记录的增删改查操作
 */
@Dao
interface NotificationRecordDao {
    /**
     * 根据设备UUID获取通知记录
     */
    @Query("SELECT * FROM notification_records WHERE deviceUuid = :deviceUuid ORDER BY time DESC")
    suspend fun getByDevice(deviceUuid: String): List<NotificationRecordEntity>

    /**
     * 插入或更新通知记录
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: NotificationRecordEntity)

    /**
     * 批量插入或更新通知记录
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(records: List<NotificationRecordEntity>)

    /**
     * 删除通知记录
     */
    @Delete
    suspend fun delete(record: NotificationRecordEntity)

    /**
     * 根据key删除通知记录
     */
    @Query("DELETE FROM notification_records WHERE `key` = :key")
    suspend fun deleteByKey(key: String)

    /**
     * 根据设备UUID删除所有通知记录
     */
    @Query("DELETE FROM notification_records WHERE deviceUuid = :deviceUuid")
    suspend fun deleteByDevice(deviceUuid: String)

    /**
     * 根据包名和设备UUID获取通知记录数量
     */
    @Query("SELECT COUNT(*) FROM notification_records WHERE packageName = :packageName AND deviceUuid = :deviceUuid")
    suspend fun countByPackageAndDevice(
        packageName: String,
        deviceUuid: String,
    ): Int

    /**
     * 根据包名和设备UUID删除通知记录
     */
    @Query("DELETE FROM notification_records WHERE packageName = :packageName AND deviceUuid = :deviceUuid")
    suspend fun deleteByPackageAndDevice(
        packageName: String,
        deviceUuid: String,
    )

    /**
     * 取同一包名的记录，按时间倒序限制条数。
     *
     * 作为相似度比对的候选集，避免全表扫描。`sinceTime` 为下界时刻，传 0 表示不限时间；
     * 候选量本身受每包留存上限约束。
     * [deviceUuid] 为空时跨全部设备取候选。
     */
    @Query(
        "SELECT * FROM notification_records WHERE packageName = :packageName AND time >= :sinceTime " +
            "AND (:deviceUuid IS NULL OR deviceUuid = :deviceUuid) ORDER BY time DESC LIMIT :limit",
    )
    suspend fun getRecentByPackage(
        packageName: String,
        sinceTime: Long,
        limit: Int,
        deviceUuid: String?,
    ): List<NotificationRecordEntity>

    /**
     * 根据包名和设备UUID获取通知记录，按时间降序排序
     */
    @Query("SELECT * FROM notification_records WHERE packageName = :packageName AND deviceUuid = :deviceUuid ORDER BY time DESC")
    suspend fun getByPackageAndDevice(
        packageName: String,
        deviceUuid: String,
    ): List<NotificationRecordEntity>

    /**
     * 根据包名和设备UUID删除最旧的通知记录
     * @param limit 要删除的记录数量
     */
    @Query("DELETE FROM notification_records WHERE `key` IN (SELECT `key` FROM notification_records WHERE packageName = :packageName AND deviceUuid = :deviceUuid ORDER BY time ASC LIMIT :limit)")
    suspend fun deleteOldestByPackageAndDevice(
        packageName: String,
        deviceUuid: String,
        limit: Int,
    )

    /**
     * 一次取指定设备下每个包名前 [perPackageLimit] 条的记录，同时带出该包名的总条数与组内序号。
     *
     * 分组列表按页展示时只需要每组前几条；分组总数与每组条数由窗口函数一并给出，
     * 因此一次查询即可构造分组，不再「先统计、再逐包取回全部记录」。
     *
     * @param deviceUuid 设备 UUID（本机为 `local`）。
     * @param perPackageLimit 每个包名最多返回的条数。
     */
    @Query(
        """
        SELECT * FROM (
            SELECT r.*,
                   ROW_NUMBER() OVER (PARTITION BY r.packageName ORDER BY r.time DESC) AS rowIndex,
                   COUNT(*) OVER (PARTITION BY r.packageName) AS packageTotal
            FROM notification_records AS r
            WHERE r.deviceUuid = :deviceUuid
        )
        WHERE rowIndex <= :perPackageLimit
        ORDER BY time DESC
        """,
    )
    suspend fun getPreviewsByDevice(
        deviceUuid: String,
        perPackageLimit: Int,
    ): List<NotificationRecordPreview>

    /**
     * 通知历史的分组行分页源：每行一个包名分组（包名、总条数、最新时刻），按最新时刻倒序。
     *
     * 分页（LIMIT/OFFSET）由 Room 生成的 LimitOffsetPagingSource 追加。分组键即原包名，
     * 供不做包名等价映射的端使用；需要映射的端仍按映射后包名在内存中聚合并保留自建分页源。
     */
    @Query(
        """
        SELECT packageName, COUNT(*) AS packageTotal, MAX(time) AS latestTime
        FROM notification_records
        WHERE deviceUuid = :deviceUuid
        GROUP BY packageName
        ORDER BY latestTime DESC
        """,
    )
    fun getPackageRowsPagingSource(deviceUuid: String): PagingSource<Int, NotificationPackageGroupRow>

    /**
     * 取指定分组（原包名）的分组头部条目，每组最新 [perPackageLimit] 条。
     *
     * 供分页源按页把分组行转换为展示分组，避免全量取回所有分组头部。
     */
    @Query(
        """
        SELECT * FROM (
            SELECT r.*,
                   ROW_NUMBER() OVER (PARTITION BY r.packageName ORDER BY r.time DESC) AS rowIndex,
                   COUNT(*) OVER (PARTITION BY r.packageName) AS packageTotal
            FROM notification_records AS r
            WHERE r.deviceUuid = :deviceUuid AND r.packageName IN (:packageNames)
        )
        WHERE rowIndex <= :perPackageLimit
        ORDER BY time DESC
        """,
    )
    suspend fun getPreviewsForPackages(
        deviceUuid: String,
        packageNames: List<String>,
        perPackageLimit: Int,
    ): List<NotificationRecordPreview>

    /**
     * 按原包名分页取记录，组内按时间倒序。
     *
     * 分组展开后的「查看全部」走本查询，未展开时只取预览条数。
     *
     * @param deviceUuid 设备 UUID。
     * @param packageNames 该组包含的原包名。
     * @param limit 最多返回条数。
     * @param offset 跳过条数。
     */
    @Query(
        """
        SELECT * FROM notification_records
        WHERE deviceUuid = :deviceUuid AND packageName IN (:packageNames)
        ORDER BY time DESC
        LIMIT :limit OFFSET :offset
        """,
    )
    suspend fun getByDeviceAndPackagesPage(
        deviceUuid: String,
        packageNames: List<String>,
        limit: Int,
        offset: Int,
    ): List<NotificationRecordEntity>

    /**
     * 获取分组后的通知数量统计（按最新时间排序）
     */
    @Query(
        """
        SELECT packageName, COUNT(*) as count, MAX(time) as latestTime
        FROM notification_records
        WHERE deviceUuid = :deviceUuid
        GROUP BY packageName
        ORDER BY latestTime DESC
    """,
    )
    suspend fun getPackageCountByDevice(deviceUuid: String): List<PackageCount>
}

/**
 * 包名统计
 */
data class PackageCount(
    val packageName: String,
    val count: Int,
    val latestTime: Long,
)

/**
 * 记录预览行：记录本体 + 所属包名内的序号与总条数。
 *
 * @param record 记录本体。
 * @param rowIndex 包名内的序号，从 1 开始按时间倒序。
 * @param packageTotal 该包名下的记录总数。
 */
data class NotificationRecordPreview(
    @Embedded val record: NotificationRecordEntity,
    val rowIndex: Int,
    val packageTotal: Int,
)

/**
 * 通知历史分组行：包名分组、组内总条数与最新时刻。
 *
 * @param packageName 分组键（原包名）。
 * @param packageTotal 该包名下的记录总数。
 * @param latestTime 该包名下的最新记录时刻。
 */
data class NotificationPackageGroupRow(
    val packageName: String,
    val packageTotal: Int,
    val latestTime: Long,
)
