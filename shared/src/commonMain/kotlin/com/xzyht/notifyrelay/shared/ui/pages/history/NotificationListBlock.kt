package com.xzyht.notifyrelay.shared.ui.pages.history

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import com.xzyht.notifyrelay.base.util.time.TimestampFormatter
import com.xzyht.notifyrelay.domain.feature.notification.history.GroupedNotifications
import com.xzyht.notifyrelay.domain.feature.notification.history.NotificationHistoryEntry
import com.xzyht.notifyrelay.shared.ui.common.filetype.FileTypeIcon
import com.xzyht.notifyrelay.shared.ui.common.filetype.FileTypeResolver
import com.xzyht.notifyrelay.shared.ui.common.layout.topAppBarScrollInset
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.bottomBarClearance
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.BadgedBox
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Delete
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.TextStyles
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/**
 * 按数据源键重建的列表滚动状态。
 *
 * 列表内容换了一份数据源（例如切换历史设备）时，旧位置的下标指向的是另一份内容，
 * 因此换键即丢弃旧位置、回到顶部；同一键下的刷新（新增、删除）保留当前位置。
 *
 * @param stateKey 数据源键。
 * @returns 该键对应的列表状态。
 */
@Composable
private fun rememberLazyListStateForKey(stateKey: Any): LazyListState = rememberSaveable(stateKey, saver = LazyListState.Saver) { LazyListState() }

/** 收起态每组展示的条目数。 */
private const val PREVIEW_COUNT = 3

/** 单条即整组时的列表项类型，供 LazyColumn 复用组合。 */
private const val SINGLE_ITEM = 0

/** 多条分组时的列表项类型。 */
private const val GROUPED_ITEM = 1

/** 展开后组内条目行的列表项类型。 */
private const val ENTRY_ITEM = 2

/**
 * 通知历史列表：按包名分组，分组与组内条目均可侧滑删除。
 *
 * 分页流只带每组头部条目，[entriesOf] 取展开后补齐的组内条目。
 * 侧滑容器与文件传输历史共用 [SwipeToDeleteContainer]。
 */
@Composable
fun NotificationListBlock(
    pagingItems: LazyPagingItems<GroupedNotifications>,
    scrollStateKey: Any,
    entriesOf: (GroupedNotifications) -> List<NotificationHistoryEntry>,
    getCachedAppInfo: (String?) -> Pair<String, ImageBitmap?>,
    expandedGroups: Set<String>,
    installedPackages: Set<String>,
    actionPort: NotificationActionPort,
    colorScheme: Colors,
    textStyles: TextStyles,
    deleteWidthPx: Float,
    deleteWidth: Dp,
    onToggleGroup: (String) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onDeleteNotification: (String) -> Unit,
) {
    if (pagingItems.itemCount > 0) {
        LazyColumn(
            state = rememberLazyListStateForKey(scrollStateKey),
            modifier = Modifier.fillMaxSize(),
            // 顶栏过渡带的高度与底栏垫块都进 contentPadding：条目从过渡带下穿出，
            // 末尾留出底栏等高垫块避免最后一条被遮住。
            contentPadding =
                PaddingValues(
                    top = topAppBarScrollInset(),
                    bottom = bottomBarClearance(),
                ),
        ) {
            items(
                count = pagingItems.itemCount,
                key = { index -> pagingItems[index]?.packageName ?: "group-$index" },
                contentType = { index -> if (pagingItems[index]?.totalCount == 1) SINGLE_ITEM else GROUPED_ITEM },
            ) { index ->
                val group = pagingItems[index] ?: return@items
                val groupKey = group.packageName
                val sortedList = entriesOf(group)
                SwipeToDeleteContainer(
                    itemKey = groupKey,
                    deleteWidthPx = deleteWidthPx,
                    deleteWidth = deleteWidth,
                    onDelete = {
                        // 单条即整组时只删这一条，否则删整组
                        val only = sortedList.firstOrNull()
                        if (group.totalCount == 1 && only != null) {
                            onDeleteNotification(only.key)
                        } else {
                            onDeleteGroup(groupKey)
                        }
                    },
                    icon = MiuixIcons.Delete,
                    actionLabel = "删除",
                    actionColor = colorScheme.error,
                ) {
                    if (group.totalCount == 1) {
                        val record = sortedList.firstOrNull() ?: return@SwipeToDeleteContainer
                        val (_, appIcon) = getCachedAppInfo(record.packageName)
                        NotificationCard(
                            record = record,
                            appIcon = appIcon,
                            actionPort = actionPort,
                            getCachedAppInfo = getCachedAppInfo,
                            cardColor = colorScheme.surface,
                            contentColor = colorScheme.onSurface,
                            installedPackages = installedPackages,
                        )
                    } else {
                        NotificationGroupCard(
                            group = group,
                            groupKey = groupKey,
                            sortedList = sortedList,
                            expanded = expandedGroups.contains(groupKey),
                            getCachedAppInfo = getCachedAppInfo,
                            actionPort = actionPort,
                            installedPackages = installedPackages,
                            colorScheme = colorScheme,
                            textStyles = textStyles,
                            deleteWidthPx = deleteWidthPx,
                            deleteWidth = deleteWidth,
                            onToggleGroup = onToggleGroup,
                            onDeleteNotification = onDeleteNotification,
                        )
                    }
                }
            }
        }
    }
}

/** 多条目分组卡片：收起时列出前三条，展开时逐条可侧滑删除。 */
@Composable
private fun NotificationGroupCard(
    group: GroupedNotifications,
    groupKey: String,
    sortedList: List<NotificationHistoryEntry>,
    expanded: Boolean,
    getCachedAppInfo: (String?) -> Pair<String, ImageBitmap?>,
    actionPort: NotificationActionPort,
    installedPackages: Set<String>,
    colorScheme: Colors,
    textStyles: TextStyles,
    deleteWidthPx: Float,
    deleteWidth: Dp,
    onToggleGroup: (String) -> Unit,
    onDeleteNotification: (String) -> Unit,
) {
    val appInfo: Pair<String, ImageBitmap?> = getCachedAppInfo(groupKey)
    val (appName, appIcon) = appInfo
    val groupTitle =
        when {
            group.appName.isNotBlank() -> group.appName
            appName.isNotBlank() -> appName
            groupKey.isNotBlank() -> groupKey
            else -> "(未知应用)"
        }
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
        onClick = { onToggleGroup(groupKey) },
        cornerRadius = 12.dp,
        insideMargin = PaddingValues(12.dp),
        colors =
            CardDefaults.defaultColors(
                color = colorScheme.surface,
                contentColor = colorScheme.onSurface,
            ),
        // 展开时不显示按压效果
        showIndication = !expanded,
        // 展开时不显示按压反馈
        pressFeedbackType = if (expanded) PressFeedbackType.None else PressFeedbackType.Sink,
    ) {
        val showList = if (expanded) sortedList else sortedList.take(PREVIEW_COUNT)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BadgedBox(
                badge = {
                    if (!expanded && group.totalCount > showList.size) {
                        Badge(
                            containerColor = colorScheme.disabledOnSurface,
                            contentColor = Color.White,
                        ) {
                            Text(text = group.totalCount.toString())
                        }
                    }
                },
            ) {
                if (appIcon != null) {
                    Image(
                        bitmap = appIcon,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                    )
                } else {
                    FileTypeIcon(type = FileTypeResolver.APK, iconSize = 32.dp)
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = groupTitle,
                style = textStyles.title3.copy(color = colorScheme.onSurface),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = TimestampFormatter.format(group.latestTime),
                style = textStyles.body2.copy(color = colorScheme.onSurfaceSecondary),
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = if (expanded) "收起" else "展开",
                style = textStyles.body2.copy(color = colorScheme.primary),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (!expanded) {
            showList.forEachIndexed { idx, record ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 标题应为原始通知标题而非应用名
                    Text(
                        text = record.title ?: "(无标题)",
                        style =
                            textStyles.body2.copy(
                                color = colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                            ),
                        modifier = Modifier.weight(0.4f),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = record.text ?: "(无内容)",
                        style = textStyles.body2.copy(color = colorScheme.onSurfaceSecondary),
                        modifier = Modifier.weight(0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (idx < showList.lastIndex) {
                    HorizontalDivider(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                        color = colorScheme.outline,
                        thickness = 1.dp,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
            ) {
                items(
                    count = sortedList.size,
                    key = { itemIndex -> sortedList[itemIndex].key },
                    contentType = { ENTRY_ITEM },
                ) { itemIndex ->
                    val record = sortedList[itemIndex]
                    SwipeToDeleteContainer(
                        itemKey = record.key,
                        deleteWidthPx = deleteWidthPx,
                        deleteWidth = deleteWidth,
                        onDelete = { onDeleteNotification(record.key) },
                        icon = MiuixIcons.Delete,
                        actionLabel = "删除",
                        actionColor = colorScheme.error,
                    ) {
                        Column {
                            val (_, appIcon1) = getCachedAppInfo(record.packageName)
                            NotificationCard(
                                record = record,
                                appIcon = appIcon1,
                                actionPort = actionPort,
                                getCachedAppInfo = getCachedAppInfo,
                                cardColor = colorScheme.surfaceContainer,
                                contentColor = colorScheme.onSurface,
                                installedPackages = installedPackages,
                            )
                        }
                    }
                }
            }
        }
    }
}
