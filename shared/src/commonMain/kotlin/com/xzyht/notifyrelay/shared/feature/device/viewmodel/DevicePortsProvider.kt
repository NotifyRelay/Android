package com.xzyht.notifyrelay.shared.feature.device.viewmodel

import androidx.compose.runtime.staticCompositionLocalOf
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DevicePortsProvider

/** 设备端口提供者的注入点。 */
val LocalDevicePortsProvider = staticCompositionLocalOf<DevicePortsProvider?> { null }
