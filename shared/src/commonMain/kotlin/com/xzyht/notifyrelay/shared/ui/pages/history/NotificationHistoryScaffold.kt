package com.xzyht.notifyrelay.shared.ui.pages.history

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import com.xzyht.notifyrelay.domain.feature.notification.history.GroupedNotifications
import com.xzyht.notifyrelay.domain.feature.notification.history.NotificationHistoryEntry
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
