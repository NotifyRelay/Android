package com.xzyht.notifyrelay.shared.ui.pages.history

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.base.util.time.TimestampFormatter
import com.xzyht.notifyrelay.shared.platform.port.file.FileTransferEvents
import com.xzyht.notifyrelay.shared.platform.port.file.FileTransferRecord
import com.xzyht.notifyrelay.shared.platform.port.file.LocalFileSharePort
import com.xzyht.notifyrelay.shared.platform.port.file.LocalFileTransferHistoryPort
import com.xzyht.notifyrelay.shared.platform.port.file.TransferDirection
import com.xzyht.notifyrelay.shared.platform.port.file.TransferItem
import com.xzyht.notifyrelay.shared.platform.port.file.TransferState
import com.xzyht.notifyrelay.shared.ui.common.filetype.FileTypeIcon
import com.xzyht.notifyrelay.shared.ui.common.format.bytesToReadable
import com.xzyht.notifyrelay.shared.ui.common.preference.ToolbarActionButton
import com.xzyht.notifyrelay.superislandui.island.render.MarqueeText
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close2
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/**
 * 文件传输历史子页（历史大页的第三个页签）。
 *
 * 顶部是进行中的传输（等待接收、传输中），左滑露出「取消」；下方是已落库的历史记录，
 * 左滑露出「删除」。进行中条目带线性进度条，历史里的失败条目只剩已传/总量文本。
 * 外壳与清除交互见 [HistoryClearScaffold]。
 */
@Composable
fun FileTransferHistoryScreen() {
    val sharePort = LocalFileSharePort.current
    val historyPort = LocalFileTransferHistoryPort.current
    val colorScheme = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles

    // 端口缺失时用一次空流占位：切换订阅会打断 Room 的观察，故按端口实例 remember
    val transfersFlow: Flow<List<TransferItem>> =
        remember(sharePort) { sharePort?.transfers ?: MutableStateFlow<List<TransferItem>>(emptyList()) }
    val historyFlow: Flow<List<FileTransferRecord>> =
        remember(historyPort) { historyPort?.observe() ?: MutableStateFlow<List<FileTransferRecord>>(emptyList()) }
    val transfers by transfersFlow.collectAsState(initial = emptyList())
    val history by historyFlow.collectAsState(initial = emptyList())

    val active = transfers.filter { it.state == TransferState.PENDING || it.state == TransferState.RUNNING }
    val canOpenDownloadDir = history.any { it.direction == TransferDirection.INBOUND }
    val (deleteWidthPx, deleteWidth) = rememberDeleteSwipeWidth()

    HistoryClearScaffold(
        showClearAction = history.isNotEmpty(),
        onClear = { historyPort?.clear() },
        colorScheme = colorScheme,
        contentPadding = 12.dp,
        // 目录入口常驻在悬浮工具栏里，与清除按钮并排；列表因此从页面顶端开始滚动。
        toolbarActions =
            if (canOpenDownloadDir && sharePort != null) {
                {
                    ToolbarActionButton(
                        text = "打开下载目录",
                        onClick = { sharePort.openDownloadDir() },
                    )
                }
            } else {
                null
            },
        content = {
            if (active.isNotEmpty()) {
                Text(
                    text = "进行中",
                    style = textStyles.body1,
                    color = colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                active.forEach { item ->
                    SwipeToDeleteContainer(
                        itemKey = item.xid.toString(),
                        deleteWidthPx = deleteWidthPx,
                        deleteWidth = deleteWidth,
                        onDelete = { sharePort?.cancelTransfer(item.xid) },
                        icon = MiuixIcons.Symbol.Close2,
                        actionLabel = "取消",
                        actionColor = colorScheme.secondaryVariant,
                    ) {
                        TransferCard(
                            title = item.fileName,
                            stateLabel = stateText(item.state),
                            stateColor = colorScheme.primary,
                            detail =
                                directionText(
                                    item.direction,
                                    item.peerName,
                                ) + "  " + progressText(item.done, item.total),
                            timeLabel = null,
                            progress = runningProgress(item),
                            errorText = null,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (history.isEmpty() && active.isEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "暂无传输记录",
                    style = textStyles.body1,
                    color = colorScheme.onSurfaceSecondary,
                )
            } else if (history.isNotEmpty()) {
                GroupedHistoryLazyGrid {
                    items(items = history, key = { it.id }) { record ->
                        SwipeToDeleteContainer(
                            itemKey = record.id,
                            deleteWidthPx = deleteWidthPx,
                            deleteWidth = deleteWidth,
                            onDelete = { historyPort?.delete(record.id) },
                            icon = MiuixIcons.Symbol.Delete,
                            actionLabel = "删除",
                            actionColor = colorScheme.error,
                        ) {
                            TransferCard(
                                title = record.fileName,
                                stateLabel = stateText(record.state),
                                stateColor =
                                    if (record.state == TransferState.FAILED) {
                                        colorScheme.error
                                    } else {
                                        colorScheme.onSurfaceSecondary
                                    },
                                detail =
                                    directionText(
                                        record.direction,
                                        record.peerName,
                                    ) + "  " + historySizeText(record),
                                timeLabel = TimestampFormatter.format(record.time),
                                progress = null,
                                errorText =
                                    record.errorCode?.let {
                                        "失败原因：" +
                                            FileTransferEvents.errorTextOf(
                                                it,
                                            )
                                    },
                            )
                        }
                    }
                }
            }
        },
    )
}

/** 卡片头部图标的边长：与标题、副行合起来的两行高度相当。 */
private val HEADER_ICON_SIZE = 40.dp

/**
 * 一张传输卡片：图标占满头部，标题与副行在其右侧。
 *
 * 卡片启用按动反馈但不注册点击行为：列表项的动作都交给侧滑。
 */
@Composable
private fun TransferCard(
    title: String,
    stateLabel: String,
    stateColor: Color,
    detail: String,
    timeLabel: String?,
    progress: Float?,
    errorText: String?,
) {
    val colorScheme = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles
    val scrollActivation = rememberHistoryCardScrollActivation()
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .then(scrollActivation.modifier)
                .focusable(),
        cornerRadius = 12.dp,
        insideMargin = PaddingValues(12.dp),
        // 与通知卡片同色：页面底色是 background，卡片必须用 surface 才浮得起来
        colors = CardDefaults.defaultColors(color = colorScheme.surface, contentColor = colorScheme.onSurface),
        pressFeedbackType = PressFeedbackType.Tilt,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FileTypeIcon(path = title, iconSize = HEADER_ICON_SIZE)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // 文件名单行滚动：长文件名不换行，卡片高度保持一致
                    Box(modifier = Modifier.weight(1f)) {
                        MarqueeText(
                            text = title,
                            style = textStyles.title3,
                            color = colorScheme.onSurface,
                            enabled = scrollActivation.active,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = stateLabel,
                            style = textStyles.body2,
                            color = stateColor,
                            maxLines = 1,
                        )
                        timeLabel?.let {
                            Text(
                                text = it,
                                style = textStyles.body2,
                                color = colorScheme.onSurfaceSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = detail,
                    style = textStyles.body2,
                    color = colorScheme.onSurfaceSecondary,
                )
            }
        }
        if (progress != null) {
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = progress,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        errorText?.let {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = it,
                style = textStyles.body2,
                color = colorScheme.error,
            )
        }
    }
}

/** 副行的方向与对端文案：发送给 / 接收自。 */
private fun directionText(
    direction: TransferDirection,
    peerName: String,
): String =
    when (direction) {
        TransferDirection.OUTBOUND -> "发送给 " + peerName
        TransferDirection.INBOUND -> "接收自 " + peerName
    }

/**
 * 进行中条目的进度值；等待接收或总量未知时返回 null，由进度条走不确定态。
 */
private fun runningProgress(item: TransferItem): Float? =
    if (item.state == TransferState.RUNNING && item.total > 0) {
        (item.done.toFloat() / item.total.toFloat()).coerceIn(0f, 1f)
    } else {
        null
    }

/** 进行中的字节进度；总量未知时只给已传量。 */
private fun progressText(
    done: Long,
    total: Long,
): String = if (total <= 0) bytesToReadable(done) else bytesToReadable(done) + " / " + bytesToReadable(total)

/**
 * 历史记录的字节文案。
 *
 * 失败且记下了已传量的行给出「已传 / 总量」，其余只给总量。
 */
private fun historySizeText(record: FileTransferRecord): String =
    if (record.state == TransferState.FAILED && record.doneBytes in 1 until record.sizeBytes) {
        bytesToReadable(record.doneBytes) + " / " + bytesToReadable(record.sizeBytes)
    } else {
        bytesToReadable(record.sizeBytes)
    }

private fun stateText(state: TransferState): String =
    when (state) {
        TransferState.PENDING -> "等待接收"
        TransferState.RUNNING -> "传输中"
        TransferState.COMPLETED -> "已完成"
        TransferState.FAILED -> "失败"
    }
