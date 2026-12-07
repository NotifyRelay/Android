package com.xzyht.notifyrelay.feature.appslist.sync

import com.xzyht.notifyrelay.core.device.appsync.IconSyncManagerCore
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DeviceMessagePort

/**
 * 图标同步的平台入口。
 *
 * 同步流程本身（Rust 报文构造、请求/响应处理、字节编解码）在 [IconSyncManagerCore]；
 * 本 object 只把入站回调与请求转给 core。
 */
object IconSyncManager {
    /** 检查并（必要时）请求单个图标。 */
    fun checkAndSyncIcon(
        packageName: String,
        deviceManager: DeviceMessagePort,
        sourceDevice: DeviceInfo,
    ) {
        IconSyncManagerCore.checkAndSyncIcon(packageName, deviceManager, sourceDevice)
    }

    /** 批量请求多个包名图标。 */
    suspend fun requestIconsBatch(
        packageNames: List<String>,
        deviceManager: DeviceMessagePort,
        sourceDevice: DeviceInfo,
    ) {
        IconSyncManagerCore.requestIconsBatch(packageNames, deviceManager, sourceDevice)
    }

    /** 入站图标请求。 */
    fun handleIconRequest(
        requestData: String,
        deviceManager: DeviceMessagePort,
        sourceDevice: DeviceInfo,
    ) {
        IconSyncManagerCore.onInboundIconRequest(requestData, deviceManager, sourceDevice)
    }

    /** 入站图标响应。 */
    fun handleIconResponse(responseData: String) {
        IconSyncManagerCore.onInboundIconResponse(responseData)
    }
}
