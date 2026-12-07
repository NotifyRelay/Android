package com.xzyht.notifyrelay.shared.feature.device.viewmodel

import androidx.lifecycle.ViewModel
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DeviceAdminPort
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DeviceChatPort
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DevicePortsProvider
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DeviceQueryPort

/**
 * 设备端口获取的承载（平台无关）。
 *
 * 端口实例由 [DevicePortsProvider] 在平台侧提供。
 */
class DevicePortsViewModel(
    private val provider: DevicePortsProvider,
) : ViewModel() {
    fun queryPort(): DeviceQueryPort = provider.query()

    fun adminPort(): DeviceAdminPort = provider.admin()

    fun chatPort(): DeviceChatPort = provider.chat()
}
