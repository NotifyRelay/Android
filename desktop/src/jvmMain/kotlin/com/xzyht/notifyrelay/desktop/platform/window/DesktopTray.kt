package com.xzyht.notifyrelay.desktop.platform.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.xzyht.notifyrelay.shared.feature.appslist.SharedAppIcon
import com.xzyht.notifyrelay.shared.feature.scrcpy.SharedScrcpyIcon
import dev.nucleusframework.composenativetray.tray.api.Tray
import kotlinx.coroutines.delay
import javax.swing.SwingUtilities
import kotlin.time.Duration.Companion.milliseconds

/** 镜像设备分组的刷新周期（毫秒）。 */
private const val MIRROR_DEVICES_POLL_MS = 2_000L

/** 未连接 adb 的设备图标颜色：与可用项的常规着色区分。 */
private val MIRROR_DEVICE_DISCONNECTED_TINT = Color(0xFF9E9E9E)

/**
 * 托盘镜像设备条目。
 *
 * @param uuid 设备标识
 * @param displayName 菜单项显示名
 * @param adbConnected 是否已有 adb 连接
 */
internal data class TrayMirrorDevice(
    val uuid: String,
    val displayName: String,
    val adbConnected: Boolean,
)

/**
 * 托盘图标与右键菜单。
 *
 * 图标取含品牌底色的矢量资源，菜单由原生托盘后端绘制：
 * 左键单击显示主窗口，右键菜单自上而下为「显示主窗口」、「镜像设备」分组与「退出」。
 * 镜像设备分组用分割线围出，列出在线且非 PC 的设备：
 * 已连 adb 的项点击直接启动投屏；未连的项图标置灰，点击先尝试建立 adb 连接。
 *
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
) {
    // 托盘菜单只在重组时重建：按固定周期读取设备快照，上下线与 adb 状态变化即反映到菜单
    var devices by remember { mutableStateOf(mirrorDevices()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(MIRROR_DEVICES_POLL_MS.milliseconds)
            devices = mirrorDevices()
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
                    // 未连 adb 时置灰；已连时显式用图标原色，tint 传空会改用菜单主题色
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
        Item(label = "退出", onClick = { dispatch(onExit) })
    }
}

/** 原生回调可能来自系统消息循环线程，统一投递到 Swing 事件线程。 */
private fun dispatch(action: () -> Unit) {
    if (SwingUtilities.isEventDispatchThread()) action() else SwingUtilities.invokeLater(action)
}
