package com.xzyht.notifyrelay.desktop.platform.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.xzyht.notifyrelay.domain.feature.media.MiPlayAudioPortRegistry
import com.xzyht.notifyrelay.domain.feature.media.MiPlayPhase
import com.xzyht.notifyrelay.shared.feature.appslist.SharedAppIcon
import com.xzyht.notifyrelay.shared.feature.scrcpy.SharedScrcpyIcon
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.audioDeviceDisplaySymbol
import dev.nucleusframework.composenativetray.tray.api.Tray
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.symbol.toImageVector
import javax.swing.SwingUtilities
import kotlin.time.Duration.Companion.milliseconds

/** 镜像设备分组的刷新周期（毫秒）。 */
private const val MIRROR_DEVICES_POLL_MS = 2_000L

/** 未连接 adb 的设备图标颜色：与可用项的常规着色区分。 */
private val MIRROR_DEVICE_DISCONNECTED_TINT = Color(0xFF9E9E9E)

/** 托盘镜像设备条目。 */
internal data class TrayMirrorDevice(
    val uuid: String,
    val displayName: String,
    val adbConnected: Boolean,
)

/**
 * 托盘图标与右键菜单。
 *
 * 左键单击显示主窗口；右键菜单包含显示主窗口、镜像设备、音频转发子菜单与退出。
 * 音频转发子菜单在接收端运行时禁用并提示，其余情况打开菜单即开始搜索并列出可投送设备。
 * 原生托盘回调来自系统消息循环线程，动作统一切回 Swing 事件线程执行。
 */
@Composable
internal fun DesktopTray(
    tooltip: String,
    onShowWindow: () -> Unit,
    onExit: () -> Unit,
    mirrorDevices: () -> List<TrayMirrorDevice>,
    onMirrorDevice: (TrayMirrorDevice) -> Unit,
    onConnectDevice: (TrayMirrorDevice) -> Unit,
    nrDeviceTypesByIp: () -> Map<String, String>,
) {
    var devices by remember { mutableStateOf(mirrorDevices()) }
    var audioState by remember { mutableStateOf(MiPlayAudioPortRegistry.current?.snapshot()) }
    var nrTypes by remember { mutableStateOf(nrDeviceTypesByIp()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(MIRROR_DEVICES_POLL_MS.milliseconds)
            devices = mirrorDevices()
            audioState = MiPlayAudioPortRegistry.current?.snapshot()
            nrTypes = nrDeviceTypesByIp()
        }
    }

    Tray(
        icon = SharedAppIcon.tileDrawable,
        tooltip = tooltip,
        primaryAction = { dispatch(onShowWindow) },
    ) {
        Item(label = "显示主窗口", onClick = { dispatch(onShowWindow) })
        if (devices.isNotEmpty()) {
            Divider()
            val icon: ImageVector = SharedScrcpyIcon.vector()
            devices.forEach { device ->
                Item(
                    label = device.displayName,
                    icon = icon,
                    iconTint = if (device.adbConnected) SharedScrcpyIcon.fillColor else MIRROR_DEVICE_DISCONNECTED_TINT,
                    onClick = {
                        dispatch {
                            if (device.adbConnected) onMirrorDevice(device) else onConnectDevice(device)
                        }
                    },
                )
            }
        }
        Divider()
        val state = audioState
        val receiverRunning = state != null && (state.phase == MiPlayPhase.RECEIVING || state.receiver?.sessionActive == true)
        if (receiverRunning) {
            SubMenu(label = "音频转发（接收端运行中，无法投送）", isEnabled = false) {
                Item(label = "接收端运行中，无法投送", isEnabled = false)
            }
        } else {
            SubMenu(label = "音频转发") {
                val port = MiPlayAudioPortRegistry.current
                val currentState = state
                val canSend =
                    port != null &&
                        port.canSend &&
                        currentState != null &&
                        (currentState.phase == MiPlayPhase.IDLE || currentState.phase == MiPlayPhase.DISCOVERING)
                if (!canSend) {
                    Item(label = "当前不可投送", isEnabled = false)
                } else {
                    if (currentState.phase == MiPlayPhase.IDLE) {
                        LaunchedEffect(Unit) {
                            port.startDiscovery()
                            port.refresh()
                            audioState = port.snapshot()
                        }
                    }
                    val discovered = currentState.devices
                    if (discovered.isEmpty()) {
                        Item(label = if (currentState.phase == MiPlayPhase.DISCOVERING) "正在搜索..." else "未发现音频设备", isEnabled = false)
                    } else {
                        discovered.forEach { device ->
                            Item(
                                label = device.name,
                                icon = audioDeviceDisplaySymbol(device, nrTypes).toImageVector(),
                                onClick = {
                                    dispatch {
                                        val target = MiPlayAudioPortRegistry.current
                                        target?.startSend(device)
                                        target?.refresh()
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
        Divider()
        Item(label = "退出", onClick = { dispatch(onExit) })
    }
}

/** 原生回调可能来自系统消息循环线程，统一投递到 Swing 事件线程。 */
private fun dispatch(action: () -> Unit) {
    if (SwingUtilities.isEventDispatchThread()) action() else SwingUtilities.invokeLater(action)
}
