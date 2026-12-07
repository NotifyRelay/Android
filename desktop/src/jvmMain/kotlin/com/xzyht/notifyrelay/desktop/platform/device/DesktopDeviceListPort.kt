package com.xzyht.notifyrelay.desktop.platform.device

import androidx.compose.runtime.Composable
import com.xzyht.notifyrelay.desktop.platform.isWindowLandscape
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.DeviceListPort

/**
 * 桌面端设备列表端口。
 *
 * 电量与充电状态取 [PowerStatusMonitor.snapshot]（由系统电源通知驱动，与 Windows 端
 * BatteryChanged 同源），图标字体取 `:shared` 的 MDL2 字体；横屏口径与主界面端口一致（窗口宽高比）。
 */
class DesktopDeviceListPort : DeviceListPort {
    override fun localBatteryLevel(): Int = PowerStatusMonitor.snapshot.value.percent

    override fun localChargingState(): Char = if (PowerStatusMonitor.snapshot.value.charging) '1' else '0'

    @Composable
    override fun isLandscape(): Boolean = isWindowLandscape()
}
