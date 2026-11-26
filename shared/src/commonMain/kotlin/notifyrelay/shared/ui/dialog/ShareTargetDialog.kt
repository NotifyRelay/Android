package notifyrelay.shared.ui.dialog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import notifyrelay.domain.feature.device.model.DeviceInfo
import notifyrelay.domain.feature.device.service.contract.DeviceQueryPort
import notifyrelay.shared.ui.common.bytesToReadable
import notifyrelay.shared.ui.port.LocalFileSharePort
import notifyrelay.shared.ui.port.ShareFile
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.layout.BottomSheetDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowBottomSheet

/**
 * 分享目标选择弹窗。
 *
 * 设备列表取自已配对全集：在线项可点，离线项显示但不可点。
 * 目标设备单选，确认后由端口发起文件通道传输。
 */
@Composable
fun ShareTargetDialog(
    queryPort: DeviceQueryPort,
    modifier: Modifier = Modifier,
) {
    val port = LocalFileSharePort.current ?: return
    val pending by port.pending.collectAsState()
    val devices by queryPort.devices.collectAsState()
    var selected by remember { mutableStateOf<String?>(null) }

    val share = pending ?: return
    val rows = pairedRows(queryPort, devices)

    WindowBottomSheet(
        show = true,
        modifier = modifier,
        title = "选择目标设备",
        startAction = null,
        endAction = null,
        backgroundColor = BottomSheetDefaults.backgroundColor(),
        enableWindowDim = true,
        cornerRadius = BottomSheetDefaults.cornerRadius,
        sheetMaxWidth = BottomSheetDefaults.maxWidth,
        onDismissRequest = {
            selected = null
            port.cancelPending()
        },
        onDismissFinished = null,
        outsideMargin = BottomSheetDefaults.outsideMargin,
        insideMargin = BottomSheetDefaults.insideMargin,
        defaultWindowInsetsPadding = true,
        dragHandleColor = BottomSheetDefaults.dragHandleColor(),
        allowDismiss = true,
        enableNestedScroll = true,
    ) {
        DialogBody(
            summary = describeShare(share.files),
            rows = rows,
            selected = selected,
            onSelect = { selected = it },
            onCancel = {
                selected = null
                port.cancelPending()
            },
            onConfirm = {
                val target = selected ?: return@DialogBody
                port.confirm(target)
                selected = null
            },
        )
    }
}

/** 弹窗主体：摘要、设备项与底部操作。 */
@Composable
private fun DialogBody(
    summary: String,
    rows: List<Pair<DeviceInfo, Boolean>>,
    selected: String?,
    onSelect: (String) -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colorScheme = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles
    Column {
        Text(
            text = summary,
            style = textStyles.body2,
            color = colorScheme.onSurfaceSecondary,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        if (rows.isEmpty()) {
            Text(
                text = "没有已配对设备",
                style = textStyles.body2,
                color = colorScheme.onSurfaceSecondary,
            )
        }
        rows.forEach { (device, online) -> DeviceRow(device, online, selected, onSelect) }
        Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
            TextButton(text = "取消", onClick = onCancel, modifier = Modifier.fillMaxWidth())
            TextButton(
                text = "发送",
                onClick = { if (selected != null) onConfirm() },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** 单个设备项：离线项不响应点击。 */
@Composable
private fun DeviceRow(
    device: DeviceInfo,
    online: Boolean,
    selected: String?,
    onSelect: (String) -> Unit,
) {
    val colorScheme = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles
    val picked = selected == device.uuid
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .then(
                    if (online) {
                        Modifier.clickable { onSelect(device.uuid) }
                    } else {
                        Modifier
                    },
                ).padding(vertical = 10.dp),
    ) {
        Text(
            text = device.displayName + if (picked) "  ✓" else "",
            style = textStyles.body2,
            color = if (online) colorScheme.onBackground else colorScheme.onSurfaceSecondary,
        )
        Text(
            text = if (online) "在线" else "离线",
            style = textStyles.body2,
            color = colorScheme.onSurfaceSecondary,
        )
    }
}

/** 已配对设备与在线态的配对集合。 */
private fun pairedRows(
    queryPort: DeviceQueryPort,
    devices: Map<String, Pair<DeviceInfo, Boolean>>,
): List<Pair<DeviceInfo, Boolean>> =
    queryPort.getAuthenticatedDevices().keys.mapNotNull { uuid ->
        queryPort.resolveDeviceInfo(uuid)?.let { info -> info to (devices[uuid]?.second == true) }
    }

private fun describeShare(files: List<ShareFile>): String {
    if (files.isEmpty()) return "无可发送内容"
    val total = files.sumOf { it.sizeBytes }
    val head = files.first().displayName
    return if (files.size == 1) {
        "$head（${bytesToReadable(total)}）"
    } else {
        "$head 等 ${files.size} 个文件（${bytesToReadable(total)}）"
    }
}
