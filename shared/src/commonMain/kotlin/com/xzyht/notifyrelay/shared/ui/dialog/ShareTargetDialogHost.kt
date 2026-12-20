package com.xzyht.notifyrelay.shared.ui.dialog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DeviceQueryPort
import com.xzyht.notifyrelay.shared.platform.port.file.LocalFileSharePort

/**
 * 分享目标选择弹窗的挂载点。
 *
 * 订阅 [com.xzyht.notifyrelay.shared.platform.port.file.FileSharePort.pending] 后渲染 [ShareTargetDialog]：
 * 批次可能在挂载之后才写入（共享面板、窗口拖放），必须经状态订阅触发重组。
 * 挂载在两端组合根的导航容器外层，冷启动从外部分享进入时同样可见。
 */
@Composable
fun ShareTargetDialogHost(queryPort: DeviceQueryPort) {
    val port = LocalFileSharePort.current ?: return
    val pending by port.pending.collectAsState()
    if (pending != null) {
        ShareTargetDialog(queryPort = queryPort)
    }
}
