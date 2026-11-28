package notifyrelay.desktop.platform

import androidx.paging.PagingSource
import com.xzyht.notifyrelay.nativecore.device.appsync.InboundNotificationProcessor
import com.xzyht.notifyrelay.nativecore.device.appsync.RemoteAppIconCache
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import notifyrelay.data.database.entity.NotificationRecordEntity
import notifyrelay.data.database.paging.GroupPreview
import notifyrelay.data.database.paging.GroupedPagingSource
import notifyrelay.data.database.repository.DatabaseRepository
import notifyrelay.domain.feature.notification.history.AppIconInfo
import notifyrelay.domain.feature.notification.history.GroupedNotifications
import notifyrelay.domain.feature.notification.history.NotificationHistoryEntry
import notifyrelay.domain.feature.notification.history.NotificationHistoryPort

/**
 * 桌面端通知历史端口。
 *
 * 直接从 Room 读取通知记录并按应用分组；应用图标与已安装应用列表在桌面端暂不可得，
 * 因此图标为空、已安装包集合为空（包名映射退化为原包名）。
 *
 * 设备列表与 Android 同构：本机在首位，其后为来源设备 UUID；
 * 由 [deviceProvider] 提供当前已知设备，页面按设备列表的选中项取历史。
 */
class DesktopHistoryPort(
    private val repository: DatabaseRepository,
    private val deviceProvider: () -> List<String> = { listOf(InboundNotificationProcessor.localDevice()) },
) : NotificationHistoryPort {
    private val historyChangedState = MutableStateFlow(0L)
    override val historyChanged: StateFlow<Long> = historyChangedState

    private val iconUpdatesState = MutableStateFlow<Pair<String, Long>?>(null)
    override val iconUpdates: StateFlow<Pair<String, Long>?> = iconUpdatesState

    private var currentDevice: String = InboundNotificationProcessor.localDevice()

    override fun pagingSource(
        deviceUuid: String,
        installedPackages: Set<String>,
    ): PagingSource<Int, GroupedNotifications> = DesktopNotificationPagingSource(repository, deviceUuid)

    override fun deviceList(): List<String> =
        buildList {
            add(InboundNotificationProcessor.localDevice())
            deviceProvider().forEach { device ->
                if (device.isNotBlank() && device != InboundNotificationProcessor.localDevice() && device !in this) {
                    add(device)
                }
            }
        }

    override fun selectDevice(device: String) {
        currentDevice = device
        historyChangedState.value = historyChangedState.value + 1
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
    private suspend fun resolveAppName(packageName: String): String = repository.getAppByPackageName(packageName)?.appName?.takeIf { it.isNotBlank() } ?: packageName

    /** 组内全部条目：桌面端不做包名映射，分组键即原包名。 */
    override suspend fun groupEntries(packageName: String): List<NotificationHistoryEntry> =
        repository
            .getNotificationsByPackageAndDevice(packageName, currentDevice)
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
        repository.deleteNotificationByKey(key)
        historyChangedState.value = historyChangedState.value + 1
    }

    override suspend fun deleteGroup(packageName: String) {
        repository.deleteNotificationsByPackageAndDevice(packageName, currentDevice)
        historyChangedState.value = historyChangedState.value + 1
    }

    override suspend fun clearHistory() {
        repository.deleteNotificationsByDevice(currentDevice)
        historyChangedState.value = historyChangedState.value + 1
    }

    /** 外部写入后推送刷新信号，使界面重新分页。 */
    fun notifyHistoryChanged() {
        historyChangedState.value = historyChangedState.value + 1
    }
}

/**
 * 桌面端通知历史分页源：按应用分组，每组内按时间倒序。
 *
 * 与 Android 侧共用 [GroupedPagingSource]：首次加载一次取回每包头部条目与组内总数，
 * 后续翻页只用缓存。桌面端不做包名等价映射（无已安装应用概念）。
 */
private class DesktopNotificationPagingSource(
    private val repository: DatabaseRepository,
    private val deviceUuid: String,
) : GroupedPagingSource<GroupedNotifications>() {
    /** 分组键到头部条目的映射，首次加载时建立。 */
    private var previews: Map<String, List<NotificationHistoryEntry>>? = null

    override suspend fun loadGroups(): List<GroupPreview> {
        val rows = repository.getNotificationPreviewsByDevice(deviceUuid, PREVIEW_SIZE)
        if (rows.isEmpty()) return emptyList()
        previews =
            rows
                .groupBy { it.record.packageName }
                .mapValues { (_, groupRows) ->
                    groupRows.sortedByDescending { it.record.time }.map { it.record.toEntry() }
                }
        return rows
            .groupBy { it.record.packageName }
            .map { (packageName, groupRows) ->
                GroupPreview(
                    key = packageName,
                    total = groupRows.first().packageTotal,
                    latestTime = groupRows.maxOf { it.record.time },
                )
            }.sortedByDescending { it.latestTime }
    }

    override suspend fun loadPage(groups: List<GroupPreview>): List<GroupedNotifications> =
        groups.map { group ->
            val entries = previews?.get(group.key).orEmpty()
            GroupedNotifications(
                packageName = group.key,
                appName = entries.firstOrNull()?.appName?.takeIf { it.isNotBlank() } ?: group.key,
                latestTime = group.latestTime,
                notifications = entries,
                totalCount = group.total,
            )
        }

    override fun onLoadError(cause: Exception): LoadResult.Error<Int, GroupedNotifications> = if (cause is IllegalStateException) LoadResult.Error(cause) else throw cause

    private fun NotificationRecordEntity.toEntry(): NotificationHistoryEntry =
        NotificationHistoryEntry(
            key = key,
            packageName = packageName,
            appName = appName,
            title = title,
            text = text,
            time = time,
            device = deviceUuid,
        )

    private companion object {
        /** 每组头部条数，与界面收起态展示的条目数一致。 */
        const val PREVIEW_SIZE = 3
    }
}
