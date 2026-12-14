package com.xzyht.notifyrelay.ui.pages.scrcpy

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.xzyht.notifyrelay.domain.feature.device.model.SelectedDeviceInfo
import com.xzyht.notifyrelay.port.scrcpy.AndroidScrcpySettingsPort
import com.xzyht.notifyrelay.port.scrcpy.rememberAndroidScrcpySessionPort
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.LocalScrcpySessionPort
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.LocalScrcpySettingsPort
import com.xzyht.notifyrelay.shared.ui.pages.scrcpy.ScrcpyDevicePage

/**
 * 屏幕镜像设备页。
 *
 * 提供配置端口与会话端口后渲染共享设备页；全屏入口交给应用内的全屏活动。
 *
 * @param selectedDeviceInfo 设备列表传来的选中设备展示信息；设备类型用于排除 PC
 */
@Composable
fun ScrcpyDeviceScreen(selectedDeviceInfo: SelectedDeviceInfo? = null) {
    val context = LocalContext.current
    val settingsPort = remember { AndroidScrcpySettingsPort { it(null) } }
    // 会话端口取应用级单例：旋转或重建页面不销毁正在运行的投屏会话
    val sessionPort = rememberAndroidScrcpySessionPort(context)
    CompositionLocalProvider(
        LocalScrcpySettingsPort provides settingsPort,
        LocalScrcpySessionPort provides sessionPort,
    ) {
        ScrcpyDevicePage(selectedDeviceInfo)
    }
}
