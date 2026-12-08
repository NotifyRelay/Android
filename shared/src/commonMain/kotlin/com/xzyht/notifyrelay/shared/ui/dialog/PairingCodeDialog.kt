package com.xzyht.notifyrelay.shared.ui.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DevicePairingPort
import com.xzyht.notifyrelay.shared.feature.appslist.viewmodel.factoryOf
import com.xzyht.notifyrelay.shared.feature.device.pairing.LocalPairingDependencies
import com.xzyht.notifyrelay.shared.feature.device.pairing.PairingViewModel
import com.xzyht.notifyrelay.shared.feature.device.pairing.pairingCodeValidityLabel
import com.xzyht.notifyrelay.shared.platform.port.system.LocalClipboardPort
import com.xzyht.notifyrelay.shared.ui.common.glass.AppDialog
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.time.Duration.Companion.milliseconds

/** 构造 [PairingViewModel]，注入核心端口与握手等待器。 */
@Composable
private fun pairingViewModelFactory(deviceManager: DevicePairingPort): ViewModelProvider.Factory {
    val deps =
        LocalPairingDependencies.current
            ?: error("LocalPairingDependencies 未提供")
    // 工厂按依赖记忆：viewModel() 每次组合都会取一次工厂，重建则丢失已缓存的实例
    return remember(deviceManager, deps) {
        factoryOf {
            PairingViewModel(
                core = deps.core,
                pairingPort = deviceManager,
                handshakePort = deps.handshakePort,
                platform = deps.platform,
            )
        }
    }
}

@Composable
fun PairingCodeDialog(
    mode: PairingMode,
    deviceManager: DevicePairingPort,
    targetDevice: DeviceInfo? = null,
    show: Boolean,
    onDismiss: () -> Unit,
    onPairingComplete: (success: Boolean, message: String) -> Unit = { _, _ -> },
    viewModel: PairingViewModel = viewModel(factory = pairingViewModelFactory(deviceManager)),
) {
    if (!show) return

    val deps = LocalPairingDependencies.current ?: error("LocalPairingDependencies 未提供")

    val colorScheme = MiuixTheme.colorScheme

    if (mode == PairingMode.CLIENT_MODE) {
        val clipboardPort = LocalClipboardPort.current
        val displayCode =
            remember {
                viewModel.ensureDisplayCode()
            }
        // 发起阶段的任何不顺都只体现为提示；弹窗与配对码在终态到来前保持原样
        val pairingState by viewModel.state.collectAsState()
        val failure = pairingState.failure
        // 终态后按钮改为关闭：此时流程已结束，文案不该再暗示可以取消
        val dismissLabel = if (pairingState.isTerminal) "关闭" else "取消"

        LaunchedEffect(show, targetDevice?.uuid) {
            if (show && targetDevice != null) {
                delay(500.milliseconds)
                val battery = deps.batteryProvider()
                viewModel.startClientPairing(targetDevice, battery) { success, message ->
                    onPairingComplete(success, message)
                }
            }
        }

        AppDialog(
            show = show,
            title = "设备配对",
            summary = "请在目标设备上输入此配对码",
            onDismissRequest = {
                viewModel.cancelClientPairing()
                onDismiss()
            },
            content = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = displayCode ?: "",
                        fontSize = 36.sp,
                        color = colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = pairingCodeValidityLabel(),
                        style = MiuixTheme.textStyles.body2,
                        color = colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    TextButton(
                        text = "点击复制",
                        onClick = {
                            displayCode?.let { clipboardPort.copyText("配对码", it) }
                        },
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = failure ?: pairingState.hint,
                        style = MiuixTheme.textStyles.body2,
                        color = if (failure != null) colorScheme.error else colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        text = dismissLabel,
                        onClick = {
                            viewModel.cancelClientPairing()
                            onDismiss()
                        },
                    )
                }
            },
        )
    } else {
        var code by remember { mutableStateOf("") }
        var isPairing by remember { mutableStateOf(false) }
        var errorMsg by remember { mutableStateOf<String?>(null) }

        val pending = deviceManager.pendingPairing
        val remoteIp =
            remember {
                pending?.remoteIp ?: targetDevice?.ip ?: ""
            }
        val remoteUuid =
            remember {
                pending?.remoteUuid ?: targetDevice?.uuid ?: ""
            }

        AppDialog(
            show = show,
            title = "输入配对码",
            summary = targetDevice?.displayName ?: "未知设备",
            onDismissRequest = {
                if (!isPairing) onDismiss()
            },
            content = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "请输入发起端设备上显示的 6 位配对码",
                        style = MiuixTheme.textStyles.body2,
                        color = colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    PairingCodeInputField(
                        code = code,
                        onCodeChange = {
                            code = it
                            errorMsg = null
                        },
                        errorMsg = errorMsg,
                        enabled = !isPairing,
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            text = "取消",
                            enabled = !isPairing,
                            onClick = onDismiss,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(
                            text = if (isPairing) "配对中..." else "配对",
                            enabled = code.length == 6 && !isPairing,
                            onClick = {
                                if (code.length != 6 || remoteUuid.isEmpty() || remoteIp.isEmpty()) {
                                    errorMsg = "连接信息不完整，请重新发起配对"
                                    return@TextButton
                                }
                                isPairing = true
                                val battery = deps.batteryProvider()
                                viewModel.submitServerPairing(remoteUuid, remoteIp, code, battery) { result, ok ->
                                    if (ok) {
                                        onPairingComplete(true, "配对成功")
                                        onDismiss()
                                    } else {
                                        isPairing = false
                                        errorMsg = result
                                    }
                                }
                            },
                        )
                    }
                }
            },
        )
    }
}
