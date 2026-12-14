package com.xzyht.notifyrelay.ui.pages.scrcpy

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.xzyht.notifyrelay.port.scrcpy.AndroidScrcpySettingsPort
import com.xzyht.notifyrelay.port.scrcpy.rememberAndroidScrcpySessionPort
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.LocalScrcpySessionPort
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.LocalScrcpySettingsPort
import com.xzyht.notifyrelay.shared.ui.pages.scrcpy.ScrcpyAdvancedPage

/**
 * 投屏高级参数页。
 *
 * 提供配置与会话端口后渲染共享页面；编码器与摄像头尺寸列表由会话端口按需刷新。
 */
@Composable
fun ScrcpyAdvancedScreen() {
    val context = LocalContext.current
    val settingsPort = remember { AndroidScrcpySettingsPort { it(null) } }
    // 会话端口取应用级单例：高级参数页读到的是同一份正在运行的会话
    val sessionPort = rememberAndroidScrcpySessionPort(context)
    CompositionLocalProvider(
        LocalScrcpySettingsPort provides settingsPort,
        LocalScrcpySessionPort provides sessionPort,
    ) {
        ScrcpyAdvancedPage()
    }
}
