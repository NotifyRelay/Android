package com.xzyht.notifyrelay.data.database.repository

import com.xzyht.notifyrelay.data.database.dao.NotificationRecordDao
import com.xzyht.notifyrelay.data.database.entity.NotificationRecordEntity

/**
 * 通知记录留存编排：按包名与设备的留存上限裁剪，以及带裁剪的保存。
 *
 * 留存上限操作保持原有顺序：先写入或计数，再删除最旧记录；两步之间不在同一事务内。
 */
class NotificationRecordRepository(
    private val dao: NotificationRecordDao,
) {
    /** 根据包名和设备UUID删除最旧的通知记录，保留最新的指定数量。 */
    suspend fun deleteOldestNotificationsByPackageAndDevice(
        packageName: String,
        deviceUuid: String,
        keepCount: Int,
    ) {
        val totalCount = dao.countByPackageAndDevice(packageName, deviceUuid)
        if (totalCount > keepCount) {
            val deleteCount = totalCount - keepCount
            dao.deleteOldestByPackageAndDevice(packageName, deviceUuid, deleteCount)
        }
    }

    /** 保存通知记录并限制每个包名的通知数量。 */
    suspend fun saveNotificationWithLimit(
        record: NotificationRecordEntity,
        maxCountPerPackage: Int = 80,
    ) {
        dao.insert(record)
        deleteOldestNotificationsByPackageAndDevice(record.packageName, record.deviceUuid, maxCountPerPackage)
    }
}
