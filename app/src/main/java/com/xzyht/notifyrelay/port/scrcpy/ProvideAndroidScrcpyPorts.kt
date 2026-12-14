package com.xzyht.notifyrelay.port.scrcpy

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.LocalScrcpySessionPort
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.LocalScrcpySettingsPort

/**
 * 为屏幕镜像页面提供安卓端设置与会话端口。
 *
 * 设置端口按页面记忆，会话端口取应用级单例：旋转或重建页面不销毁正在运行的投屏会话。
 *
 * @param content 需要读取上述端口的页面内容。
 */
@Composable
fun ProvideAndroidScrcpyPorts(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val settingsPort = remember { AndroidScrcpySettingsPort { it(null) } }
    val sessionPort = rememberAndroidScrcpySessionPort(context)
    CompositionLocalProvider(
        LocalScrcpySettingsPort provides settingsPort,
        LocalScrcpySessionPort provides sessionPort,
        content = content,
    )
}
