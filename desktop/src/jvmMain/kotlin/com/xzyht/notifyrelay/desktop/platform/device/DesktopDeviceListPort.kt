package com.xzyht.notifyrelay.desktop.platform.device

import com.xzyht.notifyrelay.shared.ui.pages.devicelist.DeviceListPort

/**
 * 桌面端设备列表端口。
 *
 * 电量与充电状态取 [PowerStatusMonitor.snapshot]（由系统电源通知驱动，与 Windows 端
 * BatteryChanged 同源）；电池图标由 `:shared` 的共享组件渲染，不由本端口承担。
 * 布局的宽度分级由主界面按窗口宽度决定，不由本端口承担。
 */
class DesktopDeviceListPort : DeviceListPort {
    override fun localBatteryLevel(): Int = PowerStatusMonitor.snapshot.value.percent

    override fun localChargingState(): Char = if (PowerStatusMonitor.snapshot.value.charging) '1' else '0'
}
