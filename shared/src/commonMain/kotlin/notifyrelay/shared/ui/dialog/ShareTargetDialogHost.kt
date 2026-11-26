package notifyrelay.shared.ui.dialog

import androidx.compose.runtime.Composable
import notifyrelay.domain.feature.device.service.contract.DeviceQueryPort
import notifyrelay.shared.ui.port.LocalFileSharePort

/**
 * 分享目标选择弹窗的挂载点。
 *
 * 读取 [LocalFileSharePort] 的待处理批次，非空即渲染 [ShareTargetDialog]。
 * 挂载在两端组合根的导航容器外层，冷启动从外部分享进入时同样可见。
 */
@Composable
fun ShareTargetDialogHost(queryPort: DeviceQueryPort) {
    val port = LocalFileSharePort.current ?: return
    if (port.pending.value != null) {
        ShareTargetDialog(queryPort = queryPort)
    }
}
