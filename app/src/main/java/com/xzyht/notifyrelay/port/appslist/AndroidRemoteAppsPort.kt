package com.xzyht.notifyrelay.port.appslist

import android.content.Context
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.core.device.appsync.AppListSyncManagerCore
import com.xzyht.notifyrelay.core.device.appsync.RemoteAppsCacheCore
import com.xzyht.notifyrelay.domain.feature.appslist.model.RemoteAppInfo
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.feature.appslist.AppIconRepository
import com.xzyht.notifyrelay.feature.device.service.DeviceConnectionManagerSingleton
import com.xzyht.notifyrelay.feature.scrcpy.ScrcpyFullscreenActivity
import com.xzyht.notifyrelay.shared.feature.appslist.RepositoryRemoteAppsPort
import kotlinx.coroutines.flow.StateFlow

/**
 * 远端应用列表端口的 Android 侧实现。
 *
 * 置顶状态取自 [RepositoryRemoteAppsPort]；本类补图标更新信号、列表读取、刷新请求、
 * 设备解析与应用启动。
 */
class AndroidRemoteAppsPort(
    private val context: Context,
) : RepositoryRemoteAppsPort() {
    override val iconUpdates: StateFlow<Pair<String, Long>?> get() = AppIconRepository.iconUpdates

    override suspend fun remoteApps(deviceUuid: String): List<RemoteAppInfo> = RemoteAppsCacheCore.list(deviceUuid)

    override suspend fun requestAppList(deviceUuid: String): Boolean {
        val deviceManager =
            DeviceConnectionManagerSingleton
                .getDeviceMessage(context)
        val deviceInfo = findOnlineDevice(deviceUuid) ?: return false
        AppListSyncManagerCore.requestAppList(deviceManager, deviceInfo)
        return true
    }

    override fun findOnlineDevice(deviceUuid: String): DeviceInfo? {
        val deviceManager =
            DeviceConnectionManagerSingleton
                .getDeviceMessage(context)
        return deviceManager.getAuthenticatedOnlineDevices().find { it.uuid == deviceUuid }
    }

    override fun launchApp(
        app: RemoteAppInfo,
        deviceUuid: String,
        useScrcpyStartApp: Boolean,
    ) {
        // 由设备 UUID 取其当前 IP 后启动
        val device = findOnlineDevice(deviceUuid)
        if (device == null) {
            Logger
                .w("AndroidRemoteApps", "未找到在线设备: " + deviceUuid)
            return
        }
        ScrcpyFullscreenActivity.start(
            context = context,
            ip = device.ip,
            port = 5555,
            name = app.appName,
            startApp = app.packageName,
        )
    }
}
