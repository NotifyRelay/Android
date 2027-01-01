package com.xzyht.notifyrelay.data.database.repository

import com.xzyht.notifyrelay.data.database.AppDatabase
import com.xzyht.notifyrelay.data.database.dao.NotificationRecordDao
import com.xzyht.notifyrelay.data.database.entity.NotificationRecordEntity
import com.xzyht.notifyrelay.domain.feature.appslist.InstalledPackagesPortRegistry
import com.xzyht.notifyrelay.domain.feature.notification.filter.RemoteFilterPortRegistry

/**
 * 通知记录留存编排与分组键维护：按包名与设备的留存上限裁剪，以及带裁剪的保存。
 *
 * 分组键 groupPackage 在写入时按当前包名等价映射计算；映射或过滤配置变化后由
 * [refreshGroupPackages] 批量回填历史行的 groupPackage，Room 的 InvalidationTracker 自动刷新分页源。
 */
class NotificationRecordRepository(
    private val dao: NotificationRecordDao,
    private val database: AppDatabase,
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
        val prepared = if (record.groupPackage.isBlank()) record.copy(groupPackage = resolveGroupPackage(record.packageName)) else record
        dao.insert(prepared)
        deleteOldestNotificationsByPackageAndDevice(prepared.packageName, prepared.deviceUuid, maxCountPerPackage)
    }

    /** 计算某个原始包名当前应落入的分组键；映射端口缺失或 Rust 未就绪时回落原包名。 */
    fun resolveGroupPackage(packageName: String): String {
        val installed = InstalledPackagesPortRegistry.current?.installedPackagesSync() ?: emptySet()
        val port = RemoteFilterPortRegistry.current ?: return packageName
        return port.mapToLocalPackage(packageName, installed)
    }

    /**
     * 按当前包名等价映射回填全部通知记录的 groupPackage。
     *
     * 按去重后的原始包名逐个计算并批量更新，避免逐行跨进程映射；幂等，可在过滤配置同步成功后重复调用。
     */
    suspend fun refreshGroupPackages() {
        val packages = dao.distinctAllPackages()
        if (packages.isEmpty()) return
        for (packageName in packages) {
            val groupPackage = resolveGroupPackage(packageName)
            dao.updateGroupPackage(packageName, groupPackage)
        }
    }
}
