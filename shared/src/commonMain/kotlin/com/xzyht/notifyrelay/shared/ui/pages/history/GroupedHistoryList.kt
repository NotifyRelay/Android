package com.xzyht.notifyrelay.shared.ui.pages.history

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.xzyht.notifyrelay.shared.feature.notification.viewmodel.GroupedHistoryViewModel
import com.xzyht.notifyrelay.shared.ui.common.layout.topAppBarScrollInset
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.bottomBarClearance

/**
 * 分组历史页的界面状态：分页项、展开分组、组内条目缓存、应用图标缓存与侧滑删除宽度。
 *
 * @property viewModel 历史视图模型。
 * @property expandedGroups 当前展开的分组键。
 * @property appIconCache 包名到应用名与图标的缓存。
 * @property groupEntriesCache 分组键到组内条目的缓存。
 * @property pagingItems 分组分页项。
 * @property deleteWidthPx 侧滑删除宽度（像素）。
 * @property deleteWidth 侧滑删除宽度（dp）。
 */
class GroupedHistoryScreenState<TGroup : Any, TEntry : Any>(
    val viewModel: GroupedHistoryViewModel<TGroup, TEntry>,
    val expandedGroups: Set<String>,
    val appIconCache: Map<String, Pair<String, androidx.compose.ui.graphics.ImageBitmap?>>,
    val groupEntriesCache: Map<String, List<TEntry>>,
    val pagingItems: LazyPagingItems<TGroup>,
    val deleteWidthPx: Float,
    val deleteWidth: androidx.compose.ui.unit.Dp,
)

/**
 * 收集分组历史页的公共状态，并在可见分组变化时预加载应用图标。
 *
 * @param viewModel 历史视图模型。
 * @param packageNameOf 取分组包名。
 */
@Composable
fun <TGroup : Any, TEntry : Any> rememberGroupedHistoryScreenState(
    viewModel: GroupedHistoryViewModel<TGroup, TEntry>,
    packageNameOf: (TGroup) -> String,
): GroupedHistoryScreenState<TGroup, TEntry> {
    val expandedGroups by viewModel.expandedGroupKeys.collectAsState()
    val appIconCache by viewModel.appIconCache.collectAsState()
    val groupEntriesCache by viewModel.groupEntriesCache.collectAsState()
    val pagingItems = viewModel.groupedPagingFlow.collectAsLazyPagingItems()

    // 只在本页可见分组变化时补图标：itemSnapshotList 每次刷新都会产生新列表，按集合内容去重
    val groupPackages =
        pagingItems.itemSnapshotList.items
            .map(packageNameOf)
            .distinct()
    LaunchedEffect(groupPackages) {
        viewModel.preloadAppIcons(groupPackages)
    }
    val (deleteWidthPx, deleteWidth) = rememberDeleteSwipeWidth()
    return GroupedHistoryScreenState(
        viewModel = viewModel,
        expandedGroups = expandedGroups,
        appIconCache = appIconCache,
        groupEntriesCache = groupEntriesCache,
        pagingItems = pagingItems,
        deleteWidthPx = deleteWidthPx,
        deleteWidth = deleteWidth,
    )
}

/**
 * 分组历史列表的统一装配：顶底内边距、可选滚动状态与列表内容。
 *
 * 顶栏过渡带高度与底栏垫块进入 contentPadding，条目从过渡带下穿出，末尾留出底栏等高垫块。
 *
 * @param state 列表滚动状态；null 时使用内部状态。
 * @param content 列表条目。
 */
@Composable
fun GroupedHistoryLazyColumn(
    state: LazyListState? = null,
    content: LazyListScope.() -> Unit,
) {
    LazyColumn(
        state = state ?: rememberSaveable(saver = LazyListState.Saver) { LazyListState() },
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(
                top = topAppBarScrollInset(),
                bottom = bottomBarClearance(),
            ),
        content = content,
    )
}
