package com.xzyht.notifyrelay.core.device.appsync

import com.xzyht.notifyrelay.domain.feature.appslist.RemoteAppsPort
import com.xzyht.notifyrelay.domain.feature.appslist.model.RemoteAppInfo
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DeviceMessagePort

/**
 * 基于设备消息端口的远端应用端口基类。
 *
 * 统一列表读取、应用列表刷新请求与在线设备解析；子类只提供设备消息端口、
 * 图标更新信号、置顶状态与应用拉起实现。
 */
abstract class DeviceMessageRemoteAppsPort : RemoteAppsPort {
    /** 取当前设备消息端口；未就绪时返回 null。 */
    protected abstract fun deviceMessagePort(): DeviceMessagePort?

    override suspend fun remoteApps(deviceUuid: String): List<RemoteAppInfo> = RemoteAppsPortSupport.remoteApps(deviceUuid)

    override suspend fun requestAppList(deviceUuid: String): Boolean = RemoteAppsPortSupport.requestAppList(deviceMessagePort(), deviceUuid)

    override fun findOnlineDevice(deviceUuid: String): DeviceInfo? = RemoteAppsPortSupport.findOnlineDevice(deviceMessagePort(), deviceUuid)
}
