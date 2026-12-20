package com.xzyht.notifyrelay.data.database.paging

import com.xzyht.notifyrelay.data.database.history.SuperIslandHistoryStore
import com.xzyht.notifyrelay.data.database.history.toDomainEntry
import com.xzyht.notifyrelay.data.database.repository.SuperIslandHistoryRepository
import com.xzyht.notifyrelay.domain.feature.notification.history.GroupedSuperIslandHistory
import com.xzyht.notifyrelay.domain.feature.notification.history.SuperIslandHistoryEntry

/**
 * 超级岛历史分页源：按包名分组，每组内按 id 倒序。
 *
 * 首次加载一次查询取回全部分组的头部（每组前 [PREVIEW_SIZE] 条）与组内总数，
 * 图片引用按整批装配并解析为原文；后续翻页只用缓存切片，不再访问数据库。
 * 组内超出头部的条目由界面经仓储按组另取。
 *
 * 头部必须解析图片引用：界面用头部条目画分组图标，拿到未解析的图片 id 时只能回落到按包名取图标，
 * 展开后组内条目再经 [SuperIslandHistoryStore.loadGroupEntries] 解析，表现为「展开后才出现岛内图标」。
 */
class SuperIslandHistoryPagingSource(
    private val repository: SuperIslandHistoryRepository,
) : GroupedPagingSource<GroupedSuperIslandHistory>() {
    /** 分组键到头部条目的映射，首次加载时建立。 */
    private var previews: Map<String, List<SuperIslandHistoryEntry>>? = null

    override suspend fun loadGroups(): List<GroupPreview> {
        val rows = repository.getSuperIslandHistoryPreviews(PREVIEW_SIZE)
        val grouped = rows.groupBy { it.groupPackage }
        previews =
            grouped.mapValues { (_, groupRows) ->
                groupRows
                    .sortedByDescending { it.entity.id }
                    .map { it.entity.toDomainEntry(SuperIslandHistoryStore.resolvePicMap(it.entity.picMap)) }
            }
        return grouped
            .map { (groupPackage, groupRows) ->
                GroupPreview(
                    key = groupPackage,
                    total = groupRows.first().groupTotal,
                    latestTime = groupRows.maxOf { it.entity.id },
                )
            }.sortedByDescending { it.latestTime }
    }

    override suspend fun loadPage(groups: List<GroupPreview>): List<GroupedSuperIslandHistory> =
        groups.map { group ->
            val entries = previews?.get(group.key).orEmpty()
            GroupedSuperIslandHistory(
                packageName = group.key,
                appName = entries.firstOrNull()?.appName?.takeIf { it.isNotBlank() } ?: group.key,
                latestTime = group.latestTime,
                entries = entries,
                totalCount = group.total,
            )
        }

    override fun onLoadError(cause: Exception): LoadResult.Error<Int, GroupedSuperIslandHistory> {
        // 数据库不可用是唯一可恢复的失败；其余异常继续按原样暴露。
        if (cause !is IllegalStateException) throw cause
        return LoadResult.Error(cause)
    }

    private companion object {
        /** 每组头部条数。 */
        const val PREVIEW_SIZE = 3
    }
}
