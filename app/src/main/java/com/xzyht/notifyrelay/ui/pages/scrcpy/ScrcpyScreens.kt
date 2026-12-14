package com.xzyht.notifyrelay.ui.pages.scrcpy

import androidx.compose.runtime.Composable
import com.xzyht.notifyrelay.port.scrcpy.ProvideAndroidScrcpyPorts
import com.xzyht.notifyrelay.shared.ui.pages.scrcpy.ScrcpyAdvancedPage

/**
 * 投屏高级参数页。
 *
 * 提供配置与会话端口后渲染共享页面；编码器与摄像头尺寸列表由会话端口按需刷新。
 */
@Composable
fun ScrcpyAdvancedScreen() {
    ProvideAndroidScrcpyPorts {
        ScrcpyAdvancedPage()
    }
}
