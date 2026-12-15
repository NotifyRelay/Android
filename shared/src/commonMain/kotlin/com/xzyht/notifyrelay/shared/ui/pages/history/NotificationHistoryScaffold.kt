package com.xzyht.notifyrelay.shared.ui.pages.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.xzyht.notifyrelay.domain.feature.notification.history.GroupedNotifications
import com.xzyht.notifyrelay.domain.feature.notification.history.NotificationHistoryEntry
import com.xzyht.notifyrelay.shared.feature.notification.viewmodel.GroupedHistoryViewModel
import com.xzyht.notifyrelay.shared.ui.common.layout.topAppBarScrollInset
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.bottomBarClearance
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.TextStyles

/**
 * 通知历史页的外壳：清除按钮、空态与分组列表。
 *
 * 外壳本身由 [HistoryClearScaffold] 提供，与文件传输历史、超级岛历史共用。
 */
@Composable
fun NotificationHistoryScaffold(
    pagingItems: LazyPagingItems<GroupedNotifications>,
    scrollStateKey: Any,
    entriesOf: (GroupedNotifications) -> List<NotificationHistoryEntry>,
    expandedGroups: Set<String>,
    installedPackages: Set<String>,
    getCachedAppInfo: (String?) -> Pair<String, ImageBitmap?>,
    actionPort: NotificationActionPort,
    colorScheme: Colors,
    textStyles: TextStyles,
    deleteWidthPx: Float,
    deleteWidth: Dp,
    onClearHistory: () -> Unit,
    onToggleGroup: (String) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onDeleteNotification: (String) -> Unit,
) {
    HistoryClearScaffold(
        showClearAction = pagingItems.itemCount > 0,
        onClear = onClearHistory,
        colorScheme = colorScheme,
        content = {
            Column(modifier = Modifier.fillMaxSize()) {
                if (pagingItems.itemCount == 0) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "暂无通知",
                        style = textStyles.body1.copy(color = colorScheme.onSurfaceSecondary),
                    )
                } else {
                    NotificationListBlock(
                        pagingItems = pagingItems,
                        scrollStateKey = scrollStateKey,
                        entriesOf = entriesOf,
                        getCachedAppInfo = getCachedAppInfo,
                        expandedGroups = expandedGroups,
                        installedPackages = installedPackages,
                        actionPort = actionPort,
                        colorScheme = colorScheme,
                        textStyles = textStyles,
                        deleteWidthPx = deleteWidthPx,
                        deleteWidth = deleteWidth,
                        onToggleGroup = onToggleGroup,
                        onDeleteGroup = onDeleteGroup,
                        onDeleteNotification = onDeleteNotification,
                    )
                }
            }
        },
    )
}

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

/** 历史网格单列的最小宽度：窗口变宽时按可用宽度增列，窄窗口保持单列。 */
private val HistoryGridMinCellWidth = 360.dp

/** 历史网格的列间距与行间距。 */
private val HistoryGridSpacing = 12.dp

/** 当前历史网格的列数；不在 [GroupedHistoryLazyGrid] 内时按单列处理。 */
val LocalHistoryGridColumns = compositionLocalOf { 1 }

/** 按可用宽度计算历史网格列数，与 [GridCells.Adaptive] 的取整规则一致。 */
private fun historyGridColumnsFor(width: Dp): Int = ((width + HistoryGridSpacing) / (HistoryGridMinCellWidth + HistoryGridSpacing)).toInt().coerceAtLeast(1)

/**
 * 分组历史列表的统一装配：顶底内边距、可选滚动状态与自适应多列网格。
 *
 * 窗口宽度允许时按 [HistoryGridMinCellWidth] 增列，条目不再被整体限宽；展开的分组由调用方声明占满整行。
 * 实测列数经 [LocalHistoryGridColumns] 下发，供条目按是否多列调整自身高度。
 * 顶栏过渡带高度与底栏垫块进入 contentPadding，条目从过渡带下穿出，末尾留出底栏等高垫块。
 *
 * @param state 网格滚动状态；null 时使用内部状态。
 * @param content 列表条目。
 */
@Composable
fun GroupedHistoryLazyGrid(
    state: LazyGridState? = null,
    content: LazyGridScope.() -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columns = historyGridColumnsFor(maxWidth)
        CompositionLocalProvider(LocalHistoryGridColumns provides columns) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                state = state ?: rememberLazyGridState(),
                modifier = Modifier.fillMaxSize(),
                contentPadding =
                    PaddingValues(
                        top = topAppBarScrollInset(),
                        bottom = bottomBarClearance(),
                    ),
                horizontalArrangement = Arrangement.spacedBy(HistoryGridSpacing),
                verticalArrangement = Arrangement.spacedBy(HistoryGridSpacing),
                content = content,
            )
        }
    }
}
