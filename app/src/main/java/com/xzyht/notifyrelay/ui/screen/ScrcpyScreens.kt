package com.xzyht.notifyrelay.ui.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.xzyht.notifyrelay.feature.scrcpy.AndroidScrcpySessionPort
import com.xzyht.notifyrelay.feature.scrcpy.AndroidScrcpySettingsPort
import notifyrelay.shared.ui.pages.scrcpy.ScrcpyAdvancedPage
import notifyrelay.shared.ui.port.LocalScrcpySessionPort
import notifyrelay.shared.ui.port.LocalScrcpySettingsPort

/**
 * 投屏高级参数页。
 *
 * 提供配置与会话端口后渲染共享页面；编码器与摄像头尺寸列表由会话端口按需刷新。
 */
@Composable
fun ScrcpyAdvancedScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val settingsPort = remember { AndroidScrcpySettingsPort { it(null) } }
    val sessionPort = remember(context) { AndroidScrcpySessionPort(context) { _, _, _ -> } }
    CompositionLocalProvider(
        LocalScrcpySettingsPort provides settingsPort,
        LocalScrcpySessionPort provides sessionPort,
    ) {
        ScrcpyAdvancedPage()
    }
}
