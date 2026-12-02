package notifyrelay.shared.ui.pages.superisland

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.snapTo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import notifyrelay.base.util.SuperIslandImageUtils
import notifyrelay.base.util.TimestampFormatter
import notifyrelay.domain.feature.notification.history.GroupedSuperIslandHistory
import notifyrelay.domain.feature.notification.history.SuperIslandHistoryEntry
import notifyrelay.shared.ui.pages.DeleteButton
import notifyrelay.shared.ui.pages.DragValue
import notifyrelay.shared.ui.screen.BottomBarClearance
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import kotlin.math.roundToInt

/**
 * 超级岛历史列表块：按包名分组，分组与组内条目均可侧滑删除。
 *
 * 平台专属动作（点击复刻、复制原文）经 [onReplicaRequest] 与 [onCopyEntry] 注入：
 * 复刻为 null 时不响应点击。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SuperIslandHistoryListBlock(
    pagingItems: LazyPagingItems<GroupedSuperIslandHistory>,
    entriesOf: (GroupedSuperIslandHistory) -> List<SuperIslandHistoryEntry>,
    appIconFor: @Composable (SuperIslandHistoryEntry?, String?) -> ImageBitmap?,
    expandedGroups: Set<String>,
    includeImageDataOnCopy: Boolean,
    onToggleGroup: (String) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    loadEntryDetail: suspend (Long) -> SuperIslandHistoryEntry?,
    deleteWidthPx: Float,
    deleteWidth: Dp,
    onReplicaRequest: ((SuperIslandHistoryEntry) -> Unit)?,
    onCopyEntry: (SuperIslandHistoryEntry) -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        // 底栏悬浮在内容之上，末尾留出等高垫块，避免最后一条被遮住
        contentPadding = PaddingValues(bottom = BottomBarClearance),
    ) {
        items(
            count = pagingItems.itemCount,
            key = { index -> pagingItems[index]?.packageName ?: "group-" + index },
        ) { index ->
            val group = pagingItems[index] ?: return@items
            val groupKey = group.packageName
            val entries = entriesOf(group)
            val anchoredDraggableState =
                remember(groupKey, entries.size) {
                    AnchoredDraggableState(
                        initialValue = DragValue.Center,
                    )
                }

            val anchors =
                remember(groupKey, deleteWidthPx) {
                    DraggableAnchors {
                        DragValue.Center at 0f
                        DragValue.End at -deleteWidthPx
                    }
                }

            LaunchedEffect(anchoredDraggableState, anchors) {
                anchoredDraggableState.updateAnchors(anchors)
            }

            val offset by remember(anchoredDraggableState.currentValue, anchoredDraggableState.offset) {
                derivedStateOf {
                    when {
                        anchoredDraggableState.currentValue == DragValue.End -> -deleteWidthPx
                        anchoredDraggableState.offset.isNaN() -> 0f
                        else -> anchoredDraggableState.offset
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .anchoredDraggable(
                                state = anchoredDraggableState,
                                orientation = Orientation.Horizontal,
                            ).offset { IntOffset(offset.roundToInt(), 0) },
                ) {
                    SuperIslandHistoryGroupCard(
                        group = group,
                        entries = entries,
                        appIconFor = appIconFor,
                        includeImageDataOnCopy = includeImageDataOnCopy,
                        isExpanded = expandedGroups.contains(groupKey),
                        onToggleExpand = { onToggleGroup(groupKey) },
                        loadEntryDetail = loadEntryDetail,
                        deleteWidthPx = deleteWidthPx,
                        deleteWidth = deleteWidth,
                        onDeleteEntry = onDeleteEntry,
                        onReplicaRequest = onReplicaRequest,
                        onCopyEntry = onCopyEntry,
                    )
                }

                if (anchoredDraggableState.currentValue == DragValue.End) {
                    DeleteButton(
                        modifier =
                            Modifier
                                .align(Alignment.CenterEnd)
                                .width(deleteWidth)
                                .fillMaxHeight(),
                        onClick = {
                            coroutineScope.launch {
                                anchoredDraggableState.snapTo(DragValue.Center)
                            }
                            onDeleteGroup(groupKey)
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun SuperIslandHistoryGroupCard(
    group: GroupedSuperIslandHistory,
    entries: List<SuperIslandHistoryEntry>,
    appIconFor: @Composable (SuperIslandHistoryEntry?, String?) -> ImageBitmap?,
    includeImageDataOnCopy: Boolean,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    loadEntryDetail: suspend (Long) -> SuperIslandHistoryEntry?,
    deleteWidthPx: Float,
    deleteWidth: Dp,
    onDeleteEntry: (Long) -> Unit,
    onReplicaRequest: ((SuperIslandHistoryEntry) -> Unit)?,
    onCopyEntry: (SuperIslandHistoryEntry) -> Unit,
) {
    val colorScheme = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles
    val coroutineScope = rememberCoroutineScope()
    val headerEntry = entries.firstOrNull()
    val groupTitle =
        headerEntry?.appName?.takeIf { it.isNotBlank() }
            ?: headerEntry?.title?.takeIf { it.isNotBlank() }
            ?: group.packageName
    val iconPackage =
        remember(headerEntry, group.packageName) {
            headerEntry?.mappedPackage?.takeIf { it.isNotBlank() }
                ?: headerEntry?.originalPackage?.takeIf { it.isNotBlank() }
                ?: group.packageName.takeIf { group.packageName != UNKNOWN_PACKAGE_LABEL }
        }
    // 优先用岛内自带的 app 图标，没有时按包名取本机图标
    val appIconBitmap = appIconFor(headerEntry, iconPackage)
    val latestTimestamp =
        remember(headerEntry?.id) {
            headerEntry?.let { TimestampFormatter.format(it.id) }
        }

    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 8.dp,
        insideMargin = PaddingValues(12.dp),
        colors =
            CardDefaults.defaultColors(
                color = colorScheme.surface,
                contentColor = colorScheme.onSurface,
            ),
        showIndication = !isExpanded,
        pressFeedbackType = if (isExpanded) PressFeedbackType.None else PressFeedbackType.Sink,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { onToggleExpand() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SuperIslandAppIcon(appIconBitmap, iconPackage, 48.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(groupTitle, style = textStyles.body1, color = colorScheme.onSurface)
                    Text(
                        text = group.packageName + " · " + group.totalCount + " 条记录",
                        style = textStyles.body2,
                        color = colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    latestTimestamp?.let {
                        Text(
                            text = "最新时间: " + it,
                            style = textStyles.body2,
                            color = colorScheme.outline,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    text = if (isExpanded) "收起" else "展开",
                    style = textStyles.body2,
                    color = colorScheme.primary,
                )
            }

            if (isExpanded) {
                // 组内用惰性列表：一次展开可能带出上百条，每条都含 FlowRow 图片与多层文本，
                // 全部组合会让单帧测量无法完成（日志中表现为 FlowLayout.breakDownItems 长时间卡在 dispatchDraw）。
                // 高度必须有界，否则嵌套在外层 LazyColumn 里会无限测量。
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = EXPANDED_GROUP_MAX_HEIGHT),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = entries,
                        key = { entry -> entry.id },
                    ) { entry ->
                        val entryAnchoredDraggableState =
                            remember(entry.id) {
                                AnchoredDraggableState(
                                    initialValue = DragValue.Center,
                                )
                            }

                        val entryAnchors =
                            remember(entry.id, deleteWidthPx) {
                                DraggableAnchors {
                                    DragValue.Center at 0f
                                    DragValue.End at -deleteWidthPx
                                }
                            }

                        LaunchedEffect(entryAnchoredDraggableState, entryAnchors) {
                            entryAnchoredDraggableState.updateAnchors(entryAnchors)
                        }

                        val entryOffset by remember(entryAnchoredDraggableState.currentValue, entryAnchoredDraggableState.offset) {
                            derivedStateOf {
                                when {
                                    entryAnchoredDraggableState.currentValue == DragValue.End -> -deleteWidthPx
                                    entryAnchoredDraggableState.offset.isNaN() -> 0f
                                    else -> entryAnchoredDraggableState.offset
                                }
                            }
                        }

                        Box(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .anchoredDraggable(
                                            state = entryAnchoredDraggableState,
                                            orientation = Orientation.Horizontal,
                                        ).offset { IntOffset(entryOffset.roundToInt(), 0) },
                            ) {
                                SuperIslandHistoryEntryCard(
                                    entry = entry,
                                    includeImageDataOnCopy = includeImageDataOnCopy,
                                    appIconBitmap = appIconBitmap,
                                    iconPackage = iconPackage,
                                    loadEntryDetail = loadEntryDetail,
                                    onReplicaRequest = onReplicaRequest,
                                    onCopyEntry = onCopyEntry,
                                )
                            }

                            if (entryAnchoredDraggableState.currentValue == DragValue.End) {
                                DeleteButton(
                                    modifier =
                                        Modifier
                                            .align(Alignment.CenterEnd)
                                            .width(deleteWidth)
                                            .fillMaxHeight(),
                                    onClick = {
                                        coroutineScope.launch {
                                            entryAnchoredDraggableState.snapTo(DragValue.Center)
                                        }
                                        onDeleteEntry(entry.id)
                                    },
                                )
                            }
                        }
                    }
                }
            } else {
                val previewList = entries.take(PREVIEW_COUNT)
                previewList.forEachIndexed { index, entry ->
                    SuperIslandHistorySummaryRow(
                        entry = entry,
                        includeImageDataOnCopy = includeImageDataOnCopy,
                        appIconBitmap = appIconBitmap,
                        iconPackage = iconPackage,
                        loadEntryDetail = loadEntryDetail,
                        onReplicaRequest = onReplicaRequest,
                        onCopyEntry = onCopyEntry,
                    )
                    if (index < previewList.lastIndex) {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
                if (group.totalCount > previewList.size) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "... 共" + group.totalCount + "条，点击展开",
                        style = textStyles.body2,
                        color = colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}

/**
 * 历史条目的点击手势：单击请求复刻，长按载入完整条目后复制。
 *
 * @param entry 目标条目。
 * @param coroutineScope 承载载入协程的作用域。
 * @param loadEntryDetail 按 id 载入完整条目。
 * @param onReplicaRequest 单击回调；null 时单击不动作。
 * @param onCopyEntry 复制回调。
 */
private fun Modifier.historyEntryClickable(
    entry: SuperIslandHistoryEntry,
    coroutineScope: CoroutineScope,
    loadEntryDetail: suspend (Long) -> SuperIslandHistoryEntry?,
    onReplicaRequest: ((SuperIslandHistoryEntry) -> Unit)?,
    onCopyEntry: (SuperIslandHistoryEntry) -> Unit,
): Modifier =
    combinedClickable(
        onClick = {
            onReplicaRequest?.invoke(entry)
        },
        onLongClick = {
            coroutineScope.launch {
                val full =
                    try {
                        loadEntryDetail(entry.id)
                    } catch (e: IllegalStateException) {
                        null
                    }
                onCopyEntry(full ?: entry)
            }
        },
    )

@Composable
private fun SuperIslandHistorySummaryRow(
    entry: SuperIslandHistoryEntry,
    includeImageDataOnCopy: Boolean,
    appIconBitmap: ImageBitmap?,
    iconPackage: String?,
    loadEntryDetail: suspend (Long) -> SuperIslandHistoryEntry?,
    onReplicaRequest: ((SuperIslandHistoryEntry) -> Unit)?,
    onCopyEntry: (SuperIslandHistoryEntry) -> Unit,
) {
    val colorScheme = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles
    val coroutineScope = rememberCoroutineScope()

    val titleText =
        entry.title?.takeIf { it.isNotBlank() }
            ?: entry.appName?.takeIf { it.isNotBlank() }
            ?: entry.mappedPackage?.takeIf { it.isNotBlank() }
            ?: entry.originalPackage?.takeIf { it.isNotBlank() }
            ?: "超级岛事件"

    val displayTitle = parseHtmlToAnnotatedString(titleText)
    val formattedTimestamp = remember(entry.id) { TimestampFormatter.format(entry.id) }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .historyEntryClickable(entry, coroutineScope, loadEntryDetail, onReplicaRequest, onCopyEntry),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SuperIslandAppIcon(appIconBitmap, iconPackage, 44.dp)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(displayTitle, style = textStyles.body2, color = colorScheme.onSurface)
            val summaryText = entry.text
            if (!summaryText.isNullOrBlank()) {
                val summaryDisplay = if (includeImageDataOnCopy) summaryText else sanitizeImageContent(summaryText, false)
                Text(
                    text = summaryDisplay,
                    style = textStyles.body2,
                    color = colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = formattedTimestamp,
                style = textStyles.body2,
                color = colorScheme.outline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (entry.picMap.isNotEmpty()) {
                Text(
                    text = "包含图片 " + entry.picMap.size + " 张",
                    style = textStyles.body2,
                    color = colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SuperIslandHistoryEntryCard(
    entry: SuperIslandHistoryEntry,
    includeImageDataOnCopy: Boolean,
    appIconBitmap: ImageBitmap?,
    iconPackage: String?,
    loadEntryDetail: suspend (Long) -> SuperIslandHistoryEntry?,
    onReplicaRequest: ((SuperIslandHistoryEntry) -> Unit)?,
    onCopyEntry: (SuperIslandHistoryEntry) -> Unit,
) {
    val colorScheme = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles
    val coroutineScope = rememberCoroutineScope()
    val formattedTimestamp = remember(entry.id) { TimestampFormatter.format(entry.id) }
    val sanitizedDetail =
        remember(entry.text, includeImageDataOnCopy) {
            val detail = entry.text
            if (detail.isNullOrBlank()) {
                null
            } else if (includeImageDataOnCopy) {
                detail
            } else {
                sanitizeImageContent(detail, false)
            }
        }
    val sanitizedParamV2 =
        remember(entry.paramV2Raw, includeImageDataOnCopy) {
            entry.paramV2Raw?.takeIf { it.isNotBlank() }?.let {
                if (includeImageDataOnCopy) it else sanitizeImageContent(it, false)
            }
        }
    val sanitizedPayload =
        remember(entry.rawPayload, includeImageDataOnCopy) {
            entry.rawPayload?.takeIf { it.isNotBlank() }?.let {
                if (includeImageDataOnCopy) it else sanitizeImageContent(it, false)
            }
        }

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .historyEntryClickable(entry, coroutineScope, loadEntryDetail, onReplicaRequest, onCopyEntry),
    ) {
        val titleText =
            entry.appName?.takeIf { it.isNotBlank() }
                ?: entry.title?.takeIf { it.isNotBlank() }
                ?: entry.mappedPackage?.takeIf { it.isNotBlank() }
                ?: entry.originalPackage?.takeIf { it.isNotBlank() }
                ?: "超级岛事件"
        val displayTitle = parseHtmlToAnnotatedString(titleText)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SuperIslandAppIcon(appIconBitmap, iconPackage, 48.dp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(displayTitle, style = textStyles.body1, color = colorScheme.onSurface)
                sanitizedDetail?.let {
                    Text(it, style = textStyles.body2, color = colorScheme.onSurfaceVariantSummary)
                }
            }
        }

        if (entry.picMap.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                entry.picMap.forEach { (key, data) ->
                    val displayKey = key.ifBlank { "(未命名图片)" }
                    SuperIslandHistoryImage(displayKey, data)
                }
            }
        }

        val mappedPackage = entry.mappedPackage
        if (!mappedPackage.isNullOrBlank()) {
            Text("映射包名: " + mappedPackage, style = textStyles.body2, color = colorScheme.outline)
        }
        val originalPackage = entry.originalPackage
        if (!originalPackage.isNullOrBlank()) {
            Text("原始包名: " + originalPackage, style = textStyles.body2, color = colorScheme.outline)
        }
        val sourceDevice = entry.sourceDeviceUuid
        if (!sourceDevice.isNullOrBlank()) {
            Text("来源设备: " + sourceDevice, style = textStyles.body2, color = colorScheme.outline)
        }

        Text(
            text = formattedTimestamp,
            style = textStyles.body2,
            color = colorScheme.outline,
        )

        sanitizedParamV2?.let {
            Text(it, style = textStyles.body2, color = colorScheme.onSurfaceVariantSummary)
        }

        var loadedDetail by remember { mutableStateOf<SuperIslandHistoryEntry?>(null) }
        val displayPayload =
            remember(loadedDetail, sanitizedPayload, includeImageDataOnCopy) {
                loadedDetail?.rawPayload?.takeIf { it.isNotBlank() }?.let {
                    if (includeImageDataOnCopy) it else sanitizeImageContent(it, false)
                } ?: sanitizedPayload
            }
        if (!displayPayload.isNullOrBlank()) {
            Text(
                text = displayPayload,
                style = textStyles.body2,
                color = colorScheme.onSurfaceVariantSummary,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            TextButton(
                text = "加载详情",
                onClick = {
                    coroutineScope.launch {
                        val full =
                            try {
                                loadEntryDetail(entry.id)
                            } catch (e: IllegalStateException) {
                                null
                            }
                        if (full != null) {
                            loadedDetail = full
                        }
                    }
                },
            )
        }
    }
}

/** 解析简易 HTML 标签为带样式文本。 */
private fun parseHtmlToAnnotatedString(html: String) = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString(html)

/** 无法归属到具体包名时的分组标签。 */
private const val UNKNOWN_PACKAGE_LABEL = "(未知应用)"

/** 展开态组内惰性列表的高度上限；必须有界，否则嵌套在列表里会无限测量。 */
private val EXPANDED_GROUP_MAX_HEIGHT = 360.dp

/** 收起态每组展示的条目数。 */
private const val PREVIEW_COUNT = 3
