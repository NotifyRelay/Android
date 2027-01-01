package com.xzyht.notifyrelay.desktop.platform.notification

import androidx.paging.PagingSource
import com.xzyht.notifyrelay.core.device.appsync.InboundNotificationProcessor
import com.xzyht.notifyrelay.core.device.appsync.RemoteAppIconCache
import com.xzyht.notifyrelay.data.database.dao.AppDao
import com.xzyht.notifyrelay.data.database.dao.NotificationRecordDao
import com.xzyht.notifyrelay.data.database.paging.NotificationHistoryPagingSource
import com.xzyht.notifyrelay.desktop.platform.appslist.DesktopIconCodecPort
import com.xzyht.notifyrelay.domain.feature.notification.history.AppIconInfo
import com.xzyht.notifyrelay.domain.feature.notification.history.GroupedNotifications
import com.xzyht.notifyrelay.domain.feature.notification.history.HistoryChangeSignal
import com.xzyht.notifyrelay.domain.feature.notification.history.NotificationHistoryEntry
import com.xzyht.notifyrelay.domain.feature.notification.history.NotificationHistoryPort
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 桌面端通知历史端口。
 *
 * 直接从 Room 读取通知记录并按应用分组；应用图标与已安装应用列表在桌面端暂不可得，
 * 因此图标为空、已安装包集合为空（包名映射退化为原包名）。
 *
 * 当前设备由页面经 [selectDevice] 指定；设备清单在界面层统一维护。
 */
class DesktopHistoryPort(
    private val appDao: AppDao,
    private val notificationRecordDao: NotificationRecordDao,
) : HistoryChangeSignal(),
    NotificationHistoryPort {
    private val iconUpdatesState = MutableStateFlow<Pair<String, Long>?>(null)
    override val iconUpdates: StateFlow<Pair<String, Long>?> = iconUpdatesState

    private var currentDevice: String = InboundNotificationProcessor.localDevice()

    override fun pagingSource(deviceUuid: String): PagingSource<Int, GroupedNotifications> = NotificationHistoryPagingSource(notificationRecordDao, deviceUuid)

    override fun selectDevice(device: String) {
        currentDevice = device
        bumpHistoryChanged()
    }

    override fun installedPackages(): Set<String> = emptySet()

    /**
     * 历史卡片的图标与应用名。
     *
     * 图标取公共图标缓存（字节）并解码；应用名取缓存的 appName，
     * 缺失时回落到应用列表应答里带回的名字，再退化为包名。
     */
    override suspend fun appIcons(packageNames: List<String>): Map<String, AppIconInfo> =
        packageNames.associateWith { packageName ->
            AppIconInfo(
                appName = resolveAppName(packageName),
                icon = RemoteAppIconCache.cachedBytes(packageName)?.let { DesktopIconCodecPort.decodeToBitmap(it) },
            )
        }

    /** 应用显示名：优先应用表里的名字，退回包名。 */
    private suspend fun resolveAppName(packageName: String): String = appDao.getByPackageName(packageName)?.appName?.takeIf { it.isNotBlank() } ?: packageName

    /** 组内全部条目：按 groupPackage 分组键取整组条目。 */
    override suspend fun groupEntries(packageName: String): List<NotificationHistoryEntry> =
        notificationRecordDao
            .getByDeviceAndGroupsPage(currentDevice, listOf(packageName), GROUP_ENTRY_LIMIT, 0)
            .sortedByDescending { it.time }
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
            }

    override suspend fun deleteNotification(key: String) {
        notificationRecordDao.deleteByKey(key)
        bumpHistoryChanged()
    }

    override suspend fun deleteGroup(packageName: String) {
        notificationRecordDao.deleteByGroupAndDevice(packageName, currentDevice)
        bumpHistoryChanged()
    }

    override suspend fun clearHistory() {
        notificationRecordDao.deleteByDevice(currentDevice)
        bumpHistoryChanged()
    }

    private companion object {
        const val GROUP_ENTRY_LIMIT = 240
    }
}
