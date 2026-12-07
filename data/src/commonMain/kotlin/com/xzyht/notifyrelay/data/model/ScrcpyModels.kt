package com.xzyht.notifyrelay.data.model

import com.xzyht.notifyrelay.domain.feature.device.model.SelectedDeviceInfo

data class ConnectionTarget(
    val host: String,
    val port: Int,
)

data class OnlineDeviceInfo(
    val uuid: String,
    val displayName: String,
    val ip: String,
    val port: Int,
    val deviceType: String? = null,
)

/**
 * 已选设备展示信息：唯一来源为 [com.xzyht.notifyrelay.domain.feature.device.model.SelectedDeviceInfo]。
 *
 * 保留本包内名称供已按 `notifyrelay.data.model.SelectedDeviceInfo` 编译的消费方继续解析。
 */
typealias SelectedDeviceInfo = SelectedDeviceInfo
