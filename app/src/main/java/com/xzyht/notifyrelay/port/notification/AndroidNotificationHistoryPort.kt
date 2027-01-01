package com.xzyht.notifyrelay.port.notification

import android.content.Context
import androidx.compose.ui.graphics.asImageBitmap
import androidx.paging.PagingSource
import com.xzyht.notifyrelay.base.util.AppListHelper
import com.xzyht.notifyrelay.data.database.paging.NotificationHistoryPagingSource
import com.xzyht.notifyrelay.data.database.repository.DatabaseRepository
import com.xzyht.notifyrelay.domain.feature.notification.history.AppIconInfo
import com.xzyht.notifyrelay.domain.feature.notification.history.GroupedNotifications
import com.xzyht.notifyrelay.domain.feature.notification.history.HistoryChangeSignal
import com.xzyht.notifyrelay.domain.feature.notification.history.NotificationHistoryEntry
import com.xzyht.notifyrelay.domain.feature.notification.history.NotificationHistoryPort
import com.xzyht.notifyrelay.feature.appslist.AppIconRepository
import com.xzyht.notifyrelay.feature.appslist.InstalledAppsRepository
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

    override fun pagingSource(deviceUuid: String): PagingSource<Int, GroupedNotifications> =
        NotificationHistoryPagingSource(
            dao = DatabaseRepository.getInstance().notificationRecordDao,
            deviceUuid = deviceUuid,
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
     * 组内全部条目：按 groupPackage 分组键取整组条目（覆盖同一组内的全部原始包名）。
     */
    override suspend fun groupEntries(packageName: String): List<NotificationHistoryEntry> =
        withContext(Dispatchers.IO) {
            val dao = DatabaseRepository.getInstance().notificationRecordDao
            dao
                .getByDeviceAndGroupsPage(currentDevice, listOf(packageName), GROUP_ENTRY_LIMIT, 0)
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
            .deleteByGroupAndDevice(packageName, currentDevice)
        bumpHistoryChanged()
    }

    override suspend fun clearHistory() {
        DatabaseRepository.getInstance().notificationRecordDao.deleteByDevice(currentDevice)
        bumpHistoryChanged()
    }

    private companion object {
        /** 组内全量取回上限：一个分组内可能合并多个原包名，每个原包名留存上限 80。 */
        const val GROUP_ENTRY_LIMIT = 240
    }
}
