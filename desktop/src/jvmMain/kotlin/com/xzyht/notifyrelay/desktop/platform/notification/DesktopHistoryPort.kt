package com.xzyht.notifyrelay.desktop.platform.notification

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.xzyht.notifyrelay.core.device.appsync.InboundNotificationProcessor
import com.xzyht.notifyrelay.core.device.appsync.RemoteAppIconCache
import com.xzyht.notifyrelay.data.database.dao.AppDao
import com.xzyht.notifyrelay.data.database.dao.NotificationRecordDao
import com.xzyht.notifyrelay.data.database.entity.NotificationRecordEntity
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

    override fun pagingSource(
        deviceUuid: String,
        installedPackages: Set<String>,
    ): PagingSource<Int, GroupedNotifications> = DesktopNotificationPagingSource(notificationRecordDao, deviceUuid)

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

    /** 组内全部条目：桌面端不做包名映射，分组键即原包名。 */
    override suspend fun groupEntries(packageName: String): List<NotificationHistoryEntry> =
        notificationRecordDao
            .getByPackageAndDevice(packageName, currentDevice)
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
        notificationRecordDao.deleteByPackageAndDevice(packageName, currentDevice)
        bumpHistoryChanged()
    }

    override suspend fun clearHistory() {
        notificationRecordDao.deleteByDevice(currentDevice)
        bumpHistoryChanged()
    }
}

/**
 * 桌面端通知历史分页源：按应用分组，每组内按时间倒序。
 *
 * 分组行的分页（LIMIT/OFFSET 与数据变化自动失效）由 Room 生成的 LimitOffsetPagingSource 提供；
 * 本类只负责把每页的分组行与组内头部条目（每组前 [PREVIEW_SIZE] 条）装配成展示分组。
 * 桌面端不做包名等价映射（无已安装应用概念）。
 */
private class DesktopNotificationPagingSource(
    private val repository: NotificationRecordDao,
    private val deviceUuid: String,
) : PagingSource<Int, GroupedNotifications>() {
    private val groupRows = repository.getPackageRowsPagingSource(deviceUuid)

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, GroupedNotifications> =
        when (val result = groupRows.load(params)) {
            is LoadResult.Page -> {
                val groups = result.data
                val previews =
                    repository
                        .getPreviewsForPackages(deviceUuid, groups.map { it.packageName }, PREVIEW_SIZE)
                        .groupBy { it.record.packageName }
                val data =
                    groups.map { group ->
                        val entries =
                            previews[group.packageName]
                                .orEmpty()
                                .sortedByDescending { it.record.time }
                                .map { it.record.toEntry() }
                        GroupedNotifications(
                            packageName = group.packageName,
                            appName = entries.firstOrNull()?.appName?.takeIf { it.isNotBlank() } ?: group.packageName,
                            latestTime = group.latestTime,
                            notifications = entries,
                            totalCount = group.packageTotal,
                        )
                    }
                LoadResult.Page(data = data, prevKey = result.prevKey, nextKey = result.nextKey)
            }
            is LoadResult.Error -> if (result.throwable is IllegalStateException) LoadResult.Error(result.throwable) else throw result.throwable
            is LoadResult.Invalid -> LoadResult.Invalid()
        }

    override fun getRefreshKey(state: PagingState<Int, GroupedNotifications>): Int? {
        val anchorPosition = state.anchorPosition ?: return null
        return groupRows.getRefreshKey(
            PagingState(
                pages = emptyList(),
                config = state.config,
                leadingPlaceholderCount = 0,
                anchorPosition = anchorPosition,
            ),
        )
    }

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
