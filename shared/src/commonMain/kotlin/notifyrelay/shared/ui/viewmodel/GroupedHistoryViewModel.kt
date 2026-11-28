package notifyrelay.shared.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.cachedIn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import notifyrelay.domain.feature.notification.history.AppIconInfo

/**
 * 按应用分组的历史页 ViewModel 基类。
 *
 * 通知历史与超级岛历史的分组列表骨架相同：分页流只装每组头部条目，展开时补组内条目并缓存，
 * 数据变化时整体重建。差异只有「从哪个端口取分页源与图标」「分组键与头部条目字段」三点，
 * 由子类实现。
 *
 * @param TGroup 分组元素类型。
 * @param TEntry 组内条目类型。
 */
abstract class GroupedHistoryViewModel<TGroup : Any, TEntry : Any>(
    /** 一次加载的分组数。 */
    private val groupPageSize: Int = DEFAULT_GROUP_PAGE_SIZE,
) : ViewModel() {
    /** 图标缓存与预加载逻辑两个历史页共用，见 [HistoryIconCache]。 */
    private val iconCache =
        HistoryIconCache(viewModelScope) { packageNames -> appIconsOf(packageNames) }

    /** 包名到「应用名 + 图标」的映射。 */
    val appIconCache: StateFlow<Map<String, Pair<String, androidx.compose.ui.graphics.ImageBitmap?>>> = iconCache.icons

    /** 已展开分组的组内条目；逻辑见 [GroupEntriesCache]。 */
    private val groupEntries =
        GroupEntriesCache(viewModelScope) { groupKey -> groupEntriesOf(groupKey) }

    /** 分组键到组内条目的映射。 */
    val groupEntriesCache: StateFlow<Map<String, List<TEntry>>> = groupEntries.entries

    /** 已展开的分组键集合。 */
    private val expandedGroups = MutableStateFlow<Set<String>>(emptySet())

    /** 展开状态，供界面读取。 */
    val expandedGroupKeys: StateFlow<Set<String>> = expandedGroups

    /** 列表重建信号；删除、清空与外部写入都会触发。 */
    private val refreshSignal = MutableStateFlow(0L)

    /** 分组分页流。 */
    @OptIn(ExperimentalCoroutinesApi::class)
    val groupedPagingFlow: Flow<PagingData<TGroup>> =
        refreshSignal
            .flatMapLatest {
                Pager(
                    PagingConfig(
                        pageSize = groupPageSize,
                        initialLoadSize = groupPageSize,
                        enablePlaceholders = false,
                    ),
                ) { pagingSourceOf() }.flow
            }.cachedIn(viewModelScope)

    /**
     * 订阅外部写入信号。
     *
     * 收到信号即丢弃组内条目缓存并重建分页流。
     *
     * @param changes 变化信号。
     */
    protected fun observeHistoryChanged(changes: kotlinx.coroutines.flow.Flow<Long>) {
        viewModelScope.launch {
            changes.collect { signal ->
                groupEntries.clear()
                refreshSignal.value = signal
            }
        }
    }

    /** 订阅图标更新信号，使缓存中的图标随之失效并补回。 */
    protected fun observeIcons(updates: kotlinx.coroutines.flow.Flow<Pair<String, Long>?>) = observeIconUpdates(updates, iconCache)

    /**
     * 展开或收起分组；展开时若组内条目尚未取回则请求一次。
     *
     * @param groupKey 分组键。
     */
    fun toggleGroupExpansion(groupKey: String) {
        val expanding =
            expandedGroups
                .updateAndGet {
                    val next = it.toMutableSet()
                    if (!next.add(groupKey)) next.remove(groupKey)
                    next
                }.contains(groupKey)
        if (expanding) groupEntries.load(groupKey)
    }

    /**
     * 分组要展示的条目：已取回组内全量时用它，否则用分页头部。
     *
     * @param group 分页流给出的分组。
     * @returns 组内条目。
     */
    fun entriesOf(group: TGroup): List<TEntry> = groupEntries.entriesOf(groupKeyOf(group), headerEntriesOf(group))

    /** 批量补图标；参数与缓存去重由 [HistoryIconCache.preload] 负责。 */
    fun preloadAppIcons(packageNames: List<String>) = iconCache.preload(packageNames)

    /** 丢弃组内条目缓存并重建分页流。 */
    protected fun refresh() {
        groupEntries.clear()
        refreshSignal.value = refreshSignal.value + 1
    }

    /** 构造分页源。 */
    protected abstract fun pagingSourceOf(): PagingSource<Int, TGroup>

    /** 批量取图标信息。 */
    protected abstract suspend fun appIconsOf(packageNames: List<String>): Map<String, AppIconInfo>

    /** 按分组键取组内全部条目。 */
    protected abstract suspend fun groupEntriesOf(groupKey: String): List<TEntry>

    /** 取分组的分组键。 */
    protected abstract fun groupKeyOf(group: TGroup): String

    /** 取分页流里该分组的头部条目。 */
    protected abstract fun headerEntriesOf(group: TGroup): List<TEntry>

    private companion object {
        /** 默认一次加载的分组数。 */
        const val DEFAULT_GROUP_PAGE_SIZE = 20
    }
}
