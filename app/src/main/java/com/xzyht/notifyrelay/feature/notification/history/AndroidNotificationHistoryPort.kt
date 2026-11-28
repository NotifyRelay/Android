package com.xzyht.notifyrelay.feature.notification.history

import android.content.Context
import androidx.compose.ui.graphics.asImageBitmap
import androidx.paging.PagingSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import notifyrelay.data.database.repository.DatabaseRepository
import notifyrelay.domain.feature.notification.filter.RemoteFilterPortRegistry
import notifyrelay.domain.feature.notification.history.AppIconInfo
import notifyrelay.domain.feature.notification.history.GroupedNotifications
import notifyrelay.domain.feature.notification.history.NotificationHistoryEntry
import notifyrelay.domain.feature.notification.history.NotificationHistoryPort

/** 以数据库与现有仓库实现通知历史端口。 */
class AndroidNotificationHistoryPort(
    private val context: Context,
) : NotificationHistoryPort {
    private val _historyChanged = MutableStateFlow(0L)
    override val historyChanged: StateFlow<Long> = _historyChanged

    override val iconUpdates: StateFlow<Pair<String, Long>?>
        get() = com.xzyht.notifyrelay.feature.appslist.AppIconRepository.iconUpdates

    private var currentDevice: String = "本机"

    override fun pagingSource(
        deviceUuid: String,
        installedPackages: Set<String>,
    ): PagingSource<Int, GroupedNotifications> =
        NotificationHistoryPagingSource(
            repository = DatabaseRepository.getInstance(),
            deviceUuid = deviceUuid,
            installedPackages = installedPackages,
        )

    override fun deviceList(): List<String> = com.xzyht.notifyrelay.feature.device.model.NotificationRepository.deviceList

    override fun selectDevice(device: String) {
        currentDevice = device
        com.xzyht.notifyrelay.feature.device.model.NotificationRepository.currentDevice = device
        _historyChanged.value = _historyChanged.value + 1
    }

    override fun installedPackages(): Set<String> =
        com.xzyht.notifyrelay.feature.appslist.InstalledAppsRepository
            .getInstalledPackageNames(context)

    override suspend fun appIcons(packageNames: List<String>): Map<String, AppIconInfo> =
        packageNames.associateWith { pkg ->
            val appName =
                runCatching {
                    notifyrelay.base.util.AppListHelper
                        .getApplicationLabel(context, pkg)
                }.getOrDefault(pkg)
            val icon =
                runCatching {
                    com.xzyht.notifyrelay.feature.appslist.AppIconRepository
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
            val repository = DatabaseRepository.getInstance()
            val installed = installedPackages()
            val sourcePackages =
                repository
                    .getPackageCountByDevice(currentDevice)
                    .map { it.packageName }
                    .filter { it == packageName || RemoteFilterPortRegistry.current?.mapToLocalPackage(it, installed) == packageName }
                    .distinct()
            if (sourcePackages.isEmpty()) return@withContext emptyList()
            repository
                .getNotificationsByPackagesPage(currentDevice, sourcePackages, sourcePackages.size * PER_PACKAGE_LIMIT, 0)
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
        DatabaseRepository.getInstance().deleteNotificationByKey(key)
        _historyChanged.value = _historyChanged.value + 1
    }

    override suspend fun deleteGroup(packageName: String) {
        DatabaseRepository
            .getInstance()
            .deleteNotificationsByPackageAndDevice(packageName, currentDevice)
        _historyChanged.value = _historyChanged.value + 1
    }

    override suspend fun clearHistory() {
        DatabaseRepository.getInstance().deleteNotificationsByDevice(currentDevice)
        _historyChanged.value = _historyChanged.value + 1
    }

    private companion object {
        /** 每个原包名的留存上限；组内全量取回按「原包名个数 × 该上限」设查询上限。 */
        const val PER_PACKAGE_LIMIT = 80
    }
}
