package com.xzyht.notifyrelay.port.device

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import com.xzyht.notifyrelay.base.util.BatteryUtils
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.DeviceListPort

/** 以 [Context] 与 [LocalConfiguration] 实现 [DeviceListPort]。 */
class AndroidDeviceListPort(
    private val context: Context,
) : DeviceListPort {
    override fun localBatteryLevel(): Int = BatteryUtils.getBatteryLevel(context)

    override fun localChargingState(): Char = if (BatteryUtils.isCharging(context)) '1' else '0'

    @Composable
    override fun isLandscape(): Boolean = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
}
