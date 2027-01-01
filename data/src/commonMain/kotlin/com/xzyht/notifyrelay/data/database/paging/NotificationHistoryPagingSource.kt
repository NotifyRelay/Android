package com.xzyht.notifyrelay.data.database.paging

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.xzyht.notifyrelay.data.database.dao.NotificationRecordDao
import com.xzyht.notifyrelay.data.database.entity.NotificationRecordEntity
import com.xzyht.notifyrelay.domain.feature.notification.history.GroupedNotifications
import com.xzyht.notifyrelay.domain.feature.notification.history.NotificationHistoryEntry

/**
 * 通知历史分页源：按 groupPackage 分组，每组内按时间倒序。
 *
 * 分组行的分页（LIMIT/OFFSET 与数据变化自动失效）由 Room 生成的 LimitOffsetPagingSource 提供；
 * 本类只负责把每页的分组行与组内头部条目（每组前 [PREVIEW_SIZE] 条）装配成展示分组。
 * 分组键 groupPackage 在写入通知记录时按包名等价映射计算，映射变化后由通知仓储批量回填。
 */
class NotificationHistoryPagingSource(
    private val dao: NotificationRecordDao,
    private val deviceUuid: String,
) : PagingSource<Int, GroupedNotifications>() {
    private val groupRows = dao.getGroupRowsPagingSource(deviceUuid)

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, GroupedNotifications> =
        delegatePageLoad(groupRows, params) { result ->
            run {
                val groups = result.data
                val previews =
                    dao
                        .getPreviewsForGroups(deviceUuid, groups.map { it.groupPackage }, PREVIEW_SIZE)
                        .groupBy { it.record.groupPackage }
                val data =
                    groups.map { group ->
                        val entries =
                            previews[group.groupPackage]
                                .orEmpty()
                                .sortedByDescending { it.record.time }
                                .map { it.record.toNotificationEntry(deviceUuid) }
                        GroupedNotifications(
                            packageName = group.groupPackage,
                            appName = entries.firstOrNull()?.appName?.takeIf { it.isNotBlank() } ?: group.groupPackage,
                            latestTime = group.latestTime,
                            notifications = entries,
                            totalCount = group.packageTotal,
                        )
                    }
                data
            }
        }

    override fun getRefreshKey(state: PagingState<Int, GroupedNotifications>): Int? = forwardRefreshKey(groupRows, state)

    private companion object {
        /** 每组头部条数，与界面收起态展示的条目数一致。 */
        const val PREVIEW_SIZE = 3
    }
}

/**
 * 把展示分页锚点位置按当前分页配置转发给底层 Room 生成的分页源，取得重建时的刷新键。
 *
 * @param rows 底层 Room 生成的分页源
 * @param state 展示分页源持有的 PagingState
 */
internal fun <T : Any, R : Any> forwardRefreshKey(
    rows: PagingSource<Int, R>,
    state: PagingState<Int, T>,
): Int? {
    val anchorPosition = state.anchorPosition ?: return null
    return rows.getRefreshKey(
        PagingState(
            pages = emptyList(),
            config = state.config,
            leadingPlaceholderCount = 0,
            anchorPosition = anchorPosition,
        ),
    )
}

/** 把通知记录转为历史展示条目。 */
internal fun NotificationRecordEntity.toNotificationEntry(deviceUuid: String): NotificationHistoryEntry =
    NotificationHistoryEntry(
        key = key,
        packageName = packageName,
        appName = appName,
        title = title,
        text = text,
        time = time,
        device = deviceUuid,
    )

/** 委托 Room 分组行分页源加载一页并把分组行装配成展示数据。 */
internal suspend fun <T : Any, R : Any> delegatePageLoad(
    rows: PagingSource<Int, R>,
    params: PagingSource.LoadParams<Int>,
    build: suspend (PagingSource.LoadResult.Page<Int, R>) -> List<T>,
): PagingSource.LoadResult<Int, T> =
    when (val result = rows.load(params)) {
        is PagingSource.LoadResult.Page -> PagingSource.LoadResult.Page(data = build(result), prevKey = result.prevKey, nextKey = result.nextKey)
        is PagingSource.LoadResult.Error -> PagingSource.LoadResult.Error(result.throwable)
        is PagingSource.LoadResult.Invalid -> PagingSource.LoadResult.Invalid()
    }
