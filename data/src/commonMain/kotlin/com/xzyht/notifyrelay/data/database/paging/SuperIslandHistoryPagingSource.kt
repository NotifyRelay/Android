package com.xzyht.notifyrelay.data.database.paging

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.xzyht.notifyrelay.data.database.history.SuperIslandHistoryStore
import com.xzyht.notifyrelay.data.database.history.toDomainEntry
import com.xzyht.notifyrelay.data.database.repository.SuperIslandHistoryRepository
import com.xzyht.notifyrelay.domain.feature.notification.history.GroupedSuperIslandHistory
import com.xzyht.notifyrelay.domain.feature.notification.history.SuperIslandHistoryEntry

/**
 * 超级岛历史分页源：按包名分组，每组内按 id 倒序。
 *
 * 分组行的分页（LIMIT/OFFSET 与数据变化自动失效）由 Room 生成的 LimitOffsetPagingSource 提供；
 * 本类只负责把每页的分组行与组内头部条目（每组前 [PREVIEW_SIZE] 条）装配成展示分组。
 * 组内超出头部的条目由界面经仓储按组另取。
 *
 * 头部必须解析图片引用：界面用头部条目画分组图标，拿到未解析的图片 id 时只能回落到按包名取图标，
 * 展开后组内条目再经 [SuperIslandHistoryStore.loadGroupEntries] 解析，表现为「展开后才出现岛内图标」。
 */
class SuperIslandHistoryPagingSource(
    private val repository: SuperIslandHistoryRepository,
) : PagingSource<Int, GroupedSuperIslandHistory>() {
    private val groupRows = repository.groupRowsPagingSource()

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, GroupedSuperIslandHistory> =
        when (val result = groupRows.load(params)) {
            is LoadResult.Page -> {
                val groups = result.data
                val previews =
                    repository
                        .getSuperIslandHistoryPreviewsForGroups(groups.map { it.groupPackage }, PREVIEW_SIZE)
                        .groupBy { it.groupPackage }
                val data =
                    groups.map { group ->
                        val entries =
                            previews[group.groupPackage]
                                .orEmpty()
                                .sortedByDescending { it.entity.id }
                                .map { preview ->
                                    val picMap = SuperIslandHistoryStore.resolvePicMap(preview.entity.picMap)
                                    val domainEntry: SuperIslandHistoryEntry = preview.entity.toDomainEntry(picMap)
                                    domainEntry
                                }
                        GroupedSuperIslandHistory(
                            packageName = group.groupPackage,
                            appName = entries.firstOrNull()?.appName?.takeIf { it.isNotBlank() } ?: group.groupPackage,
                            latestTime = group.latestTime,
                            entries = entries,
                            totalCount = group.groupTotal,
                        )
                    }
                LoadResult.Page(data = data, prevKey = result.prevKey, nextKey = result.nextKey)
            }
            is LoadResult.Error -> LoadResult.Error(result.throwable)
            is LoadResult.Invalid -> LoadResult.Invalid()
        }

    override fun getRefreshKey(state: PagingState<Int, GroupedSuperIslandHistory>): Int? {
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

    private companion object {
        /** 每组头部条数。 */
        const val PREVIEW_SIZE = 3
    }
}
