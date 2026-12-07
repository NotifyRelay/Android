package com.xzyht.notifyrelay.desktop.device

import androidx.compose.runtime.Composable
import com.xzyht.notifyrelay.domain.feature.device.model.SelectedDeviceInfo
import com.xzyht.notifyrelay.shared.ui.pages.scrcpy.ScrcpyDevicePage

/**
 * 桌面端屏幕镜像页。
 *
 * 渲染 :shared 的共享设备页；配置端口与会话端口由 [com.xzyht.notifyrelay.desktop.platform.ProvideDesktopUiPorts] 注入。
 *
 * @param selectedDeviceInfo 设备列表传来的选中设备展示信息；设备类型用于排除 PC
 */
@Composable
internal fun DesktopScrcpyScreen(selectedDeviceInfo: SelectedDeviceInfo? = null) {
    ScrcpyDevicePage(selectedDeviceInfo)
}
