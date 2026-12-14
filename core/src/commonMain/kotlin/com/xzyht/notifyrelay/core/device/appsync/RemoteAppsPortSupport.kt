package com.xzyht.notifyrelay.core.device.appsync

import com.xzyht.notifyrelay.domain.feature.appslist.model.RemoteAppInfo
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DeviceMessagePort

/** 远端应用端口的公共操作：列表读取、刷新请求与在线设备解析。 */
object RemoteAppsPortSupport {
    /** 读取指定设备的远端应用列表。 */
    suspend fun remoteApps(deviceUuid: String): List<RemoteAppInfo> = RemoteAppsCacheCore.list(deviceUuid)

    /** 向设备请求最新应用列表；设备消息端口为空或设备不在线时返回 false。 */
    suspend fun requestAppList(
        deviceMessagePort: DeviceMessagePort?,
        deviceUuid: String,
    ): Boolean {
        val manager = deviceMessagePort ?: return false
        val deviceInfo = findOnlineDevice(manager, deviceUuid) ?: return false
        AppListSyncManagerCore.requestAppList(manager, deviceInfo)
        return true
    }

    /** 从设备消息端口解析在线设备信息；不存在返回 null。 */
    fun findOnlineDevice(
        deviceMessagePort: DeviceMessagePort?,
        deviceUuid: String,
    ): DeviceInfo? = deviceMessagePort?.getAuthenticatedOnlineDevices()?.find { it.uuid == deviceUuid }
}
