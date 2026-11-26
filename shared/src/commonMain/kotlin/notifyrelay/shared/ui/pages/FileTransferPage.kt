package notifyrelay.shared.ui.pages

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import notifyrelay.shared.ui.common.ScrollableTopAppBarPage
import notifyrelay.shared.ui.common.bytesToReadable
import notifyrelay.shared.ui.port.FileTransferEvents
import notifyrelay.shared.ui.port.LocalFileSharePort
import notifyrelay.shared.ui.port.TransferDirection
import notifyrelay.shared.ui.port.TransferItem
import notifyrelay.shared.ui.port.TransferState
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 文件传输页。
 *
 * 展示进行中与最近完成的传输：进度、状态、失败原因与落盘路径；
 * 提供取消与打开下载目录。传输状态由宿主经 [LocalFileSharePort] 维护。
 *
 * @param onBack 返回上一页；由宿主的导航器提供
 */
@Composable
fun FileTransferPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val port = LocalFileSharePort.current ?: error("LocalFileSharePort 未提供")
    val transfers by port.transfers.collectAsState()
    val colorScheme = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles

    ScrollableTopAppBarPage(title = "文件传输", onBack = onBack) {
        Column(
            modifier =
                modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
        ) {
            // 下载目录只与接收有关：纯发送列表里不出现该入口
            if (transfers.any { it.direction == TransferDirection.INBOUND }) {
                Text(
                    text = "接收的文件保存在下载目录的 NotifyRelay 文件夹",
                    style = textStyles.body2,
                    color = colorScheme.onSurfaceSecondary,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                Button(onClick = { port.openDownloadDir() }, modifier = Modifier.fillMaxWidth()) {
                    Text("打开下载目录")
                }
            }
            if (transfers.isEmpty()) {
                Text(
                    text = "暂无传输记录",
                    style = textStyles.body2,
                    color = colorScheme.onSurfaceSecondary,
                )
            } else {
                transfers.forEach { item -> TransferRow(item, port) }
            }
        }
    }
}

/** 单条传输。 */
@Composable
private fun TransferRow(
    item: TransferItem,
    port: notifyrelay.shared.ui.port.FileSharePort,
) {
    val colorScheme = MiuixTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = item.fileName,
                style = MiuixTheme.textStyles.body1,
                color = colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stateText(item.state),
                style = MiuixTheme.textStyles.body2,
                color =
                    if (item.state == TransferState.FAILED) {
                        colorScheme.error
                    } else {
                        colorScheme.onSurfaceSecondary
                    },
            )
        }
        SecondaryText(peerText(item) + "  " + describeProgress(item), colorScheme.onSurfaceSecondary)
        item.errorCode?.let { code ->
            SecondaryText("失败原因：" + FileTransferEvents.errorTextOf(code), colorScheme.error)
        }
        item.path?.let { path -> SecondaryText(path, colorScheme.onSurfaceSecondary) }
        if (item.state == TransferState.PENDING || item.state == TransferState.RUNNING) {
            TextButton(text = "取消", onClick = { port.cancelTransfer(item.xid) })
        }
    }
}

/** 次级说明文本。 */
@Composable
private fun SecondaryText(
    content: String,
    color: androidx.compose.ui.graphics.Color,
) {
    Text(text = content, style = MiuixTheme.textStyles.body2, color = color)
}

/** 对端描述：按传输方向区分「发送给」与「接收自」。 */
private fun peerText(item: TransferItem): String =
    when (item.direction) {
        TransferDirection.OUTBOUND -> "发送给 " + item.peerName
        TransferDirection.INBOUND -> "接收自 " + item.peerName
    }

private fun stateText(state: TransferState): String =
    when (state) {
        TransferState.PENDING -> "等待接收"
        TransferState.RUNNING -> "传输中"
        TransferState.COMPLETED -> "已完成"
        TransferState.FAILED -> "失败"
    }

private fun describeProgress(item: TransferItem): String {
    if (item.total <= 0) return ""
    return bytesToReadable(item.done) + " / " + bytesToReadable(item.total)
}
