package com.xzyht.notifyrelay.port.notification

import android.content.Context
import androidx.compose.ui.graphics.asImageBitmap
import androidx.paging.PagingSource
import com.xzyht.notifyrelay.base.util.AppListHelper
import com.xzyht.notifyrelay.data.database.repository.DatabaseRepository
import com.xzyht.notifyrelay.domain.feature.notification.filter.RemoteFilterPortRegistry
import com.xzyht.notifyrelay.domain.feature.notification.history.AppIconInfo
import com.xzyht.notifyrelay.domain.feature.notification.history.GroupedNotifications
import com.xzyht.notifyrelay.domain.feature.notification.history.HistoryChangeSignal
import com.xzyht.notifyrelay.domain.feature.notification.history.NotificationHistoryEntry
import com.xzyht.notifyrelay.domain.feature.notification.history.NotificationHistoryPort
import com.xzyht.notifyrelay.feature.appslist.AppIconRepository
import com.xzyht.notifyrelay.feature.appslist.InstalledAppsRepository
import com.xzyht.notifyrelay.feature.notification.NotificationHistoryPagingSource
import com.xzyht.notifyrelay.feature.notification.NotificationRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/** 以数据库与现有仓库实现通知历史端口。 */
class AndroidNotificationHistoryPort(
    private val context: Context,
) : HistoryChangeSignal(),
    NotificationHistoryPort {
    override val iconUpdates: StateFlow<Pair<String, Long>?>
        get() = AppIconRepository.iconUpdates

    private var currentDevice: String = "本机"

    override fun pagingSource(
        deviceUuid: String,
        installedPackages: Set<String>,
    ): PagingSource<Int, GroupedNotifications> =
        NotificationHistoryPagingSource(
            dao = DatabaseRepository.getInstance().notificationRecordDao,
            deviceUuid = deviceUuid,
            installedPackages = installedPackages,
        )

    override fun selectDevice(device: String) {
        currentDevice = device
        NotificationRepository.currentDevice = device
        bumpHistoryChanged()
    }

    override fun installedPackages(): Set<String> =
        InstalledAppsRepository
            .getInstalledPackageNames()

    override suspend fun appIcons(packageNames: List<String>): Map<String, AppIconInfo> =
        packageNames.associateWith { pkg ->
            val appName =
                runCatching {
                    AppListHelper
                        .getApplicationLabel(context, pkg)
                }.getOrDefault(pkg)
            val icon =
                runCatching {
                    AppIconRepository
                        .getAppIconAsync(context, pkg)
                        ?.asImageBitmap()
                }.getOrNull()
            AppIconInfo(appName = appName, icon = icon)
        }

    /**
     * 组内全部条目：按映射后的分组键反查原包名，再取整组条目。
     *
     * 分组键可能对应多个原包名（本机存在多份等价应用），查询按设备与包名集合一次性完成。
     */
    override suspend fun groupEntries(packageName: String): List<NotificationHistoryEntry> =
        withContext(Dispatchers.IO) {
            val dao = DatabaseRepository.getInstance().notificationRecordDao
            val installed = installedPackages()
            val sourcePackages =
                dao
                    .getPackageCountByDevice(currentDevice)
                    .map { it.packageName }
                    .filter { it == packageName || RemoteFilterPortRegistry.current?.mapToLocalPackage(it, installed) == packageName }
                    .distinct()
            if (sourcePackages.isEmpty()) return@withContext emptyList()
            dao
                .getByDeviceAndPackagesPage(currentDevice, sourcePackages, sourcePackages.size * PER_PACKAGE_LIMIT, 0)
                .map { record ->
                    NotificationHistoryEntry(
                        key = record.key,
                        packageName = record.packageName,
                        appName = record.appName,
                        title = record.title,
                        text = record.text,
                        time = record.time,
                        device = currentDevice,
                    )
                }.sortedByDescending { it.time }
        }

    override suspend fun deleteNotification(key: String) {
        DatabaseRepository.getInstance().notificationRecordDao.deleteByKey(key)
        bumpHistoryChanged()
    }

    override suspend fun deleteGroup(packageName: String) {
        DatabaseRepository
            .getInstance()
            .notificationRecordDao
            .deleteByPackageAndDevice(packageName, currentDevice)
        bumpHistoryChanged()
    }

    override suspend fun clearHistory() {
        DatabaseRepository.getInstance().notificationRecordDao.deleteByDevice(currentDevice)
        bumpHistoryChanged()
    }

    private companion object {
        /** 每个原包名的留存上限；组内全量取回按「原包名个数 × 该上限」设查询上限。 */
        const val PER_PACKAGE_LIMIT = 80
    }
}
