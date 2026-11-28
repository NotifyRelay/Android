package notifyrelay.shared.ui.screen.devicelist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import notifyrelay.domain.feature.device.model.DeviceInfo
import notifyrelay.domain.feature.device.service.contract.DeviceAdminPort
import notifyrelay.shared.ui.dialog.PairingCodeDialog
import notifyrelay.shared.ui.dialog.PairingMode
import notifyrelay.shared.ui.dialog.RejectedDevicesDialog
import notifyrelay.shared.ui.dialog.appDialogMotion
import notifyrelay.shared.ui.port.LocalToastPort
import notifyrelay.shared.ui.port.ToastPort
import notifyrelay.shared.ui.screen.DeviceListScreenState
import notifyrelay.shared.ui.screen.devicelist.DeleteDeviceConfirmDialog
import notifyrelay.shared.ui.screen.devicelist.DeviceListPairingCodeDialog
import notifyrelay.shared.ui.screen.devicelist.RejectedDeviceRestoreDialog
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.layout.DialogDefaults
import top.yukonga.miuix.kmp.window.WindowDialog

/**
 * 配对码对话框（服务端模式 / 客户端模式两个分支）。
 *
 * 这些对话框块原先直接内联在 [DeviceListScreen] 函数体内，依赖外层闭包；
 * 抽离后原先的自由变量一律显式化为参数。配对成功后刷新已认证设备集合。
 */
@Composable
fun DeviceListPairingCodeDialog(
    state: DeviceListScreenState,
    deviceManager: DeviceAdminPort,
    onAuthedUuidsChange: (Set<String>) -> Unit,
) {
    val toastPort = LocalToastPort.current
    // 配对码对话框 - 服务端模式
    if (state.showPairingCodeDialog && state.pairingCodeDialogMode == PairingMode.SERVER_MODE) {
        PairingCodeDialog(
            mode = PairingMode.SERVER_MODE,
            deviceManager = deviceManager,
            pairingCode = state.serverPairingCode,
            show = state.showPairingCodeDialog,
            onDismiss = {
                deviceManager.cancelPendingPairing()
                state.showPairingCodeDialog = false
            },
            onPairingComplete = { success, _ -> onPairingFinished(success, state, deviceManager, onAuthedUuidsChange) },
        )
    }

    // 配对码对话框 - 客户端模式
    if (state.showPairingCodeDialog && state.pairingCodeDialogMode == PairingMode.CLIENT_MODE && state.pendingConnectDevice != null) {
        PairingCodeDialog(
            mode = PairingMode.CLIENT_MODE,
            deviceManager = deviceManager,
            targetDevice = state.pendingConnectDevice,
            show = state.showPairingCodeDialog,
            onDismiss = {
                state.showPairingCodeDialog = false
                state.pendingConnectDevice = null
            },
            onPairingComplete = { success: Boolean, _: String ->
                onPairingFinished(success, state, deviceManager, onAuthedUuidsChange, clearPendingDevice = true)
            },
        )
    }
}

/**
 * 已拒绝设备对话框：查看并恢复被拒绝的设备。
 *
 * @param findOtherUuidsWithSameIp 查找与本设备同 IP 的其它已认证设备 uuid（原为外层局部函数）。
 */
@Composable
fun RejectedDeviceRestoreDialog(
    state: DeviceListScreenState,
    deviceManager: DeviceAdminPort,
    rejectedDevices: List<DeviceInfo>,
    findOtherUuidsWithSameIp: (ip: String, exceptUuid: String) -> List<String>,
    onRejectedUuidsChange: (Set<String>) -> Unit,
) {
    if (state.showRejectedDialog) {
        val showDialog = remember { mutableStateOf(true) }
        RejectedDevicesDialog(
            showDialog = showDialog,
            rejectedDevices = rejectedDevices,
            onRestoreDevice = { device ->
                val allUuids = findOtherUuidsWithSameIp(device.ip, "") + device.uuid
                onRejectedUuidsChange(deviceManager.restoreRejectedDevices(allUuids.distinct()))
            },
            onDismiss = {
                showDialog.value = false
                state.showRejectedDialog = false
            },
        )
    }
}

/**
 * 删除设备确认对话框。
 *
 * @param onRemoveAuthedUuid 删除成功后从已认证 uuid 集合中移除该设备。
 * @param onClose 关闭对话框并清空选中/待删除状态（原为内联的四处状态写入）。
 */
@Composable
fun DeleteDeviceConfirmDialog(
    show: Boolean,
    device: DeviceInfo,
    deviceManager: DeviceAdminPort,
    coroutineScope: CoroutineScope,
    onRemoveAuthedUuid: (String) -> Unit,
    onClose: () -> Unit,
) {
    val toastPort = LocalToastPort.current

    WindowDialog(
        show = show,
        title = "删除设备",
        summary = "是否同时删除「${device.displayName}」的通知历史？",
        titleColor = DialogDefaults.titleColor(),
        summaryColor = DialogDefaults.summaryColor(),
        backgroundColor = DialogDefaults.backgroundColor(),
        enableWindowDim = true,
        onDismissRequest = onClose,
        motion = appDialogMotion(),
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DeleteDeviceButton(
                        text = "仅删除设备",
                        deleteHistory = false,
                        device = device,
                        deviceManager = deviceManager,
                        coroutineScope = coroutineScope,
                        onRemoveAuthedUuid = onRemoveAuthedUuid,
                        onClose = onClose,
                        toastPort = toastPort,
                    )
                    DeleteDeviceButton(
                        text = "删除并清除历史",
                        deleteHistory = true,
                        device = device,
                        deviceManager = deviceManager,
                        coroutineScope = coroutineScope,
                        onRemoveAuthedUuid = onRemoveAuthedUuid,
                        onClose = onClose,
                        toastPort = toastPort,
                    )
                }
            }
        },
    )
}

/**
 * 删除设备按钮：执行删除并按结果提示，是否保留历史由 [deleteHistory] 决定。
 *
 * @param text 按钮文案。
 * @param deleteHistory 是否同时清除该设备的通知历史。
 * @param device 目标设备。
 * @param deviceManager 执行删除的端口。
 * @param coroutineScope 承载删除协程的作用域。
 * @param onRemoveAuthedUuid 删除成功后从已认证 uuid 集合中移除该设备。
 * @param onClose 关闭对话框。
 * @param toastPort 失败提示出口。
 */
@Composable
private fun RowScope.DeleteDeviceButton(
    text: String,
    deleteHistory: Boolean,
    device: DeviceInfo,
    deviceManager: DeviceAdminPort,
    coroutineScope: CoroutineScope,
    onRemoveAuthedUuid: (String) -> Unit,
    onClose: () -> Unit,
    toastPort: ToastPort,
) {
    TextButton(
        text = text,
        onClick = {
            coroutineScope.launch {
                try {
                    val removed = deviceManager.removeAuthenticatedDevice(device.uuid, deleteHistory)
                    if (removed) {
                        onRemoveAuthedUuid(device.uuid)
                    } else {
                        toastPort.short("删除设备失败: 设备不存在或持久化删除未完成，请重试")
                    }
                } catch (e: Exception) {
                    toastPort.short("删除设备失败: ${e.message ?: "未知错误"}")
                }
                onClose()
            }
        },
        modifier = Modifier.weight(1f),
    )
}

/**
 * 配对结束后的收尾：成功时关闭对话框并刷新已认证设备集合。
 *
 * @param success 配对是否成功；失败时不改动界面状态。
 * @param state 设备列表界面状态。
 * @param deviceManager 提供认证表快照。
 * @param onAuthedUuidsChange 接收刷新后的已认证 uuid 集合。
 * @param clearPendingDevice 是否同时清空待连接设备。
 */
private fun onPairingFinished(
    success: Boolean,
    state: DeviceListScreenState,
    deviceManager: DeviceAdminPort,
    onAuthedUuidsChange: (Set<String>) -> Unit,
    clearPendingDevice: Boolean = false,
) {
    if (!success) return
    state.showPairingCodeDialog = false
    if (clearPendingDevice) state.pendingConnectDevice = null
    try {
        deviceManager.triggerDeviceListRefresh()
        val authMap = deviceManager.getAuthenticatedDevices()
        onAuthedUuidsChange(authMap.filter { (_, auth) -> auth.isAccepted }.keys.toSet())
    } catch (_: Exception) {
    }
}
