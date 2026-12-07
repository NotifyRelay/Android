package com.xzyht.notifyrelay.data.database.paging

import androidx.paging.PagingSource
import androidx.paging.PagingState

/**
 * 按分组的偏移分页源基类。
 *
 * 两次模型：首次加载一次性取回全部分组的头部（每组若干条、组内总数与顺序）并缓存，
 * 之后每次翻页只把缓存按 `offset` 切片，不再重查数据库。
 * 相比「先统计分组数、再逐组取回全部条目」，全过程只发一次查询。
 *
 * 子类必须保证首次加载的分组顺序稳定：分页键是分组下标的偏移，顺序变化会让已加载的页错位。
 * 组内超出头部条数的部分由界面按需另行请求，不进入分页流。
 *
 * @param T 页面元素类型。
 */
abstract class GroupedPagingSource<T : Any> : PagingSource<Int, T>() {
    /** 首次加载取得的分组头部；null 表示尚未加载。 */
    private var groups: List<GroupPreview>? = null

    /**
     * 首次加载：一次取回全部分组的头部与组内总数。
     *
     * @returns 分组头部列表，顺序即分页顺序。
     */
    protected abstract suspend fun loadGroups(): List<GroupPreview>

    /**
     * 把本页覆盖的分组头部组装成页面元素。
     *
     * @param groups 本页覆盖的分组头部，顺序与页面一致。
     * @returns 本页元素。
     */
    protected abstract suspend fun loadPage(groups: List<GroupPreview>): List<T>

    /**
     * 加载失败时构造的错误结果；调用方按自身可恢复的失败类型收窄。
     *
     * @param cause 捕获到的异常。
     * @returns 错误结果。
     */
    protected abstract fun onLoadError(cause: Exception): LoadResult.Error<Int, T>

    final override suspend fun load(params: LoadParams<Int>): LoadResult<Int, T> {
        return try {
            val offset = params.key ?: 0
            val cached = groups ?: loadGroups().also { groups = it }
            if (cached.isEmpty()) return LoadResult.Page(emptyList(), prevKey = null, nextKey = null)
            val pageGroups = cached.drop(offset).take(params.loadSize)
            val data = loadPage(pageGroups)
            val nextKey = if (offset + pageGroups.size >= cached.size) null else offset + pageGroups.size
            val prevKey = if (offset == 0) null else maxOf(offset - params.loadSize, 0)
            LoadResult.Page(data = data, prevKey = prevKey, nextKey = nextKey)
        } catch (e: Exception) {
            onLoadError(e)
        }
    }

    final override fun getRefreshKey(state: PagingState<Int, T>): Int? {
        val anchorPosition = state.anchorPosition ?: return null
        val page = state.closestPageToPosition(anchorPosition) ?: return null
        return page.prevKey?.let { it + state.config.pageSize } ?: page.nextKey?.let { it - state.config.pageSize }
    }
}

/**
 * 分组头部：一组的键、总条数与最新时间。
 *
 * @param key 分组键。
 * @param total 组内条目总数。
 * @param latestTime 组内最新条目的时刻，用于排序与展示。
 */
data class GroupPreview(
    val key: String,
    val total: Int,
    val latestTime: Long,
)
