package com.xzyht.notifyrelay.ui.pages.scrcpy

import androidx.compose.runtime.Composable
import com.xzyht.notifyrelay.domain.feature.device.model.SelectedDeviceInfo
import com.xzyht.notifyrelay.port.scrcpy.ProvideAndroidScrcpyPorts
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
    ProvideAndroidScrcpyPorts {
        ScrcpyDevicePage(selectedDeviceInfo)
    }
}
