package com.xzyht.notifyrelay.ui.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.xzyht.notifyrelay.feature.scrcpy.AndroidScrcpySessionPort
import com.xzyht.notifyrelay.feature.scrcpy.AndroidScrcpySettingsPort
import io.github.miuzarte.scrcpyforandroid.pages.ShortcutLaunchActivity
import notifyrelay.shared.ui.pages.scrcpy.ScrcpyDevicePage
import notifyrelay.shared.ui.port.LocalScrcpySessionPort
import notifyrelay.shared.ui.port.LocalScrcpySettingsPort

/**
 * 屏幕镜像设备页。
 *
 * 提供配置端口与会话端口后渲染共享设备页；全屏入口交给子模块的活动页，
 * 该活动页自带引擎交互。
 */
@Composable
fun ScrcpyDeviceScreen() {
    val context = LocalContext.current
    val settingsPort = remember { AndroidScrcpySettingsPort { it(null) } }
    val sessionPort =
        remember(context) {
            AndroidScrcpySessionPort(context) { endpoint, deviceName, settings ->
                ShortcutLaunchActivity.startFullscreenControl(
                    context = context,
                    ip = endpoint.host,
                    port = endpoint.port,
                    name = deviceName,
                )
            }
        }
    CompositionLocalProvider(
        LocalScrcpySettingsPort provides settingsPort,
        LocalScrcpySessionPort provides sessionPort,
    ) {
        ScrcpyDevicePage()
    }
}
