package notifyrelay.desktop.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.painter.Painter
import dev.nucleusframework.composenativetray.tray.api.Tray
import kotlinx.coroutines.delay
import notifyrelay.shared.feature.appslist.SharedAppIcon
import notifyrelay.shared.feature.scrcpy.SharedScrcpyIcon
import javax.swing.SwingUtilities

/** 镜像设备分组的刷新周期（毫秒）。 */
private const val MIRROR_DEVICES_POLL_MS = 2_000L

/**
 * 托盘可投屏设备。
 *
 * @param uuid 设备标识，投屏时用于取该设备的 scrcpy 配置
 * @param displayName 菜单项显示名
 */
internal data class TrayMirrorDevice(
    val uuid: String,
    val displayName: String,
)

/**
 * 托盘图标与右键菜单。
 *
 * 图标取含品牌底色的矢量资源，菜单由原生托盘后端绘制：
 * 左键单击显示主窗口，右键菜单自上而下为「显示主窗口」、「镜像设备」分组与「退出」。
 * 镜像设备分组用分割线围出，每项带屏幕镜像图标，只列在线且已有 adb 连接的安卓设备；
 * 点击直接走设备镜像页的后端启动投屏，设备集合取自 core 在线设备缓存。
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
) {
    // 托盘菜单只在重组时重建：按固定周期读取可投屏设备，上下线即反映到菜单
    var devices by remember { mutableStateOf(mirrorDevices()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(MIRROR_DEVICES_POLL_MS)
            devices = mirrorDevices()
        }
    }

    Tray(
        icon = SharedAppIcon.tileDrawable,
        tooltip = tooltip,
        primaryAction = { dispatch(onShowWindow) },
    ) {
        Item(label = "显示主窗口", onClick = { dispatch(onShowWindow) })
        // 设备项带上屏幕镜像图标；无设备时不出现该分组
        val deviceIcon: Painter? = if (devices.isEmpty()) null else SharedScrcpyIcon.painter()
        if (deviceIcon != null) {
            Divider()
            devices.forEach { device ->
                Item(
                    label = device.displayName,
                    icon = deviceIcon,
                    onClick = { dispatch { onMirrorDevice(device) } },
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
