package com.xzyht.notifyrelay.port.device

import android.content.Context
import com.xzyht.notifyrelay.base.util.BatteryUtils
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.DeviceListPort

/** 以 [Context] 实现 [DeviceListPort]。 */
class AndroidDeviceListPort(
    private val context: Context,
) : DeviceListPort {
    override fun localBatteryLevel(): Int = BatteryUtils.getBatteryLevel(context)

    override fun localChargingState(): Char = if (BatteryUtils.isCharging(context)) '1' else '0'
}
