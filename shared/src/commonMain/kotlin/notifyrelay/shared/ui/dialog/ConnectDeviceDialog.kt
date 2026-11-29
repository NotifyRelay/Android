package notifyrelay.shared.ui.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import notifyrelay.domain.feature.device.model.DeviceInfo
import notifyrelay.shared.ui.common.AppDialogButton
import notifyrelay.shared.ui.dialog.AppDialog

/**
 * 连接设备弹窗
 * 返回逻辑由父组件的 NavigationBackHandler 统一处理
 */
@Composable
fun ConnectDeviceDialog(
    showDialog: MutableState<Boolean>,
    device: DeviceInfo?,
    onConnect: (DeviceInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    if (device == null) return

    AppDialog(show = showDialog.value, title = "连接设备", summary = "是否连接设备：${device.displayName} \n(${device.uuid})？\n对方将收到认证请求。", onDismissRequest = onDismiss, content = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            AppDialogButton(
                text = "连接",
                primary = true,
                onClick = {
                    onConnect(device)
                },
            )
            AppDialogButton(
                text = "取消",
                onClick = onDismiss,
            )
        }
    })
}
