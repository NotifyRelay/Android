package com.xzyht.notifyrelay.shared.ui.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DeviceQueryPort
import com.xzyht.notifyrelay.shared.platform.port.file.LocalFileSharePort
import com.xzyht.notifyrelay.shared.platform.port.file.ShareFile
import com.xzyht.notifyrelay.shared.ui.common.format.bytesToReadable
import com.xzyht.notifyrelay.shared.ui.common.format.deviceOnlineText
import com.xzyht.notifyrelay.shared.ui.common.glass.AppCard
import com.xzyht.notifyrelay.shared.ui.common.glass.AppDialog
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close2
import top.yukonga.miuix.kmp.icon.symbol.Forward
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 分享目标选择弹窗。
 *
 * 设备列表取自已配对全集：在线项可选，离线项显示但不可选。
 * 目标设备单选，未选中时发送按钮禁用，确认后由端口发起文件通道传输。
 */
@Composable
fun ShareTargetDialog(
    queryPort: DeviceQueryPort,
) {
    val port = LocalFileSharePort.current ?: return
    val pending by port.pending.collectAsState()
    val devices by queryPort.devices.collectAsState()
    var selected by remember { mutableStateOf<String?>(null) }

    val share = pending ?: return
    val rows = pairedRows(queryPort, devices)

    AppDialog(
        show = true,
        title = "选择目标设备",
        summary = null,
        onDismissRequest = {
            selected = null
            port.cancelPending()
        },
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

/** 弹窗主体：分享摘要、设备单选列表与底部操作。 */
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
    val scrollState = rememberScrollState()

    Column(modifier = Modifier.fillMaxWidth()) {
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
        } else {
            AppCard {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .verticalScroll(scrollState),
                ) {
                    rows.forEach { (device, online) ->
                        RadioButtonPreference(
                            title = device.displayName,
                            summary = deviceOnlineText(online),
                            selected = selected == device.uuid,
                            enabled = online,
                            onClick = { onSelect(device.uuid) },
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = onCancel,
                modifier = Modifier.weight(1f),
            ) {
                Symbol(
                    symbol = MiuixIcons.Symbol.Close2,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = LocalContentColor.current,
                )
                Text(
                    text = "取消",
                    style = textStyles.button,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Button(
                onClick = onConfirm,
                enabled = selected != null,
                modifier = Modifier.weight(1f),
            ) {
                Symbol(
                    symbol = MiuixIcons.Symbol.Forward,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = LocalContentColor.current,
                )
                Text(
                    text = "发送",
                    style = textStyles.button,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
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
