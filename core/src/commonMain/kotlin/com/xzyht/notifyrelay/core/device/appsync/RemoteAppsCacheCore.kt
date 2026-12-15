package com.xzyht.notifyrelay.core.device.appsync

import com.xzyht.notifyrelay.data.database.entity.AppEntity
import com.xzyht.notifyrelay.data.database.repository.DatabaseRepository
import com.xzyht.notifyrelay.data.repository.applist.PinnedAppsRepository
import com.xzyht.notifyrelay.domain.feature.appslist.RemoteAppsPort
import com.xzyht.notifyrelay.domain.feature.appslist.model.RemoteAppInfo
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DeviceMessagePort
import kotlinx.coroutines.flow.first

/**
 * 远端应用列表缓存。
 *
 * 负责远端设备应用列表的数据库持久化，以及按设备维度读取远程应用明细：
 * - [cache] 缓存远端上报的应用列表（包名 → 应用名）
 * - [list] 按设备 UUID 读取远程应用并附带置顶状态
 */
object RemoteAppsCacheCore {
    /** 缓存远程应用列表。 */
    suspend fun cache(
        apps: Map<String, String>,
        deviceUuid: String,
    ) {
        DatabaseRepository.getInstance().appRepository.upsertAppsWithDevice(
            apps = apps,
            deviceUuid = deviceUuid,
            update = { existingApp, appName -> existingApp.copy(appName = appName, lastUpdated = System.currentTimeMillis()) },
            create = { packageName, appName ->
                AppEntity(
                    packageName = packageName,
                    appName = appName,
                    isSystemApp = false,
                    iconBytes = null,
                    isIconMissing = true,
                    lastUpdated = System.currentTimeMillis(),
                )
            },
        )
    }

    /** 获取指定设备的远程应用列表（置顶优先，其次按应用名）。 */
    suspend fun list(deviceUuid: String): List<RemoteAppInfo> {
        val assembly = DatabaseRepository.getInstance()
        val appDevices = assembly.appDeviceDao.getByDeviceUuid(deviceUuid).first()
        val packageNames = appDevices.map { it.packageName }.distinct()
        if (packageNames.isEmpty()) return emptyList()
        val apps = assembly.appDao.getByPackageNames(packageNames)
        return apps
            .map { entity ->
                RemoteAppInfo(
                    packageName = entity.packageName,
                    appName = entity.appName,
                    iconBytes = entity.iconBytes,
                    isPinned = PinnedAppsRepository.isAppPinned(deviceUuid, entity.packageName),
                    isLoading = false,
                )
            }.sortedWith(compareByDescending<RemoteAppInfo> { it.isPinned }.thenBy { it.appName })
    }
}

/**
 * 基于设备消息端口的远端应用端口基类。
 *
 * 统一列表读取、应用列表刷新请求与在线设备解析；子类只提供设备消息端口、
 * 图标更新信号、置顶状态与应用拉起实现。
 */
abstract class DeviceMessageRemoteAppsPort : RemoteAppsPort {
    /** 取当前设备消息端口；未就绪时返回 null。 */
    protected abstract fun deviceMessagePort(): DeviceMessagePort?

    /** 读取指定设备的远端应用列表。 */
    override suspend fun remoteApps(deviceUuid: String): List<RemoteAppInfo> = RemoteAppsCacheCore.list(deviceUuid)

    /** 向设备请求最新应用列表；设备消息端口为空或设备不在线时返回 false。 */
    override suspend fun requestAppList(deviceUuid: String): Boolean {
        val manager = deviceMessagePort() ?: return false
        val deviceInfo = findOnlineDevice(deviceUuid) ?: return false
        AppListSyncManagerCore.requestAppList(manager, deviceInfo)
        return true
    }

    /** 从设备消息端口解析在线设备信息；不存在返回 null。 */
    override fun findOnlineDevice(deviceUuid: String): DeviceInfo? = deviceMessagePort()?.getAuthenticatedOnlineDevices()?.find { it.uuid == deviceUuid }
}
