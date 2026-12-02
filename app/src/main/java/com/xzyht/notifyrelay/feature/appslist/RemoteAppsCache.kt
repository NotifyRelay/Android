package com.xzyht.notifyrelay.feature.appslist

import com.xzyht.notifyrelay.nativecore.device.appsync.RemoteAppsCacheCore

/**
 * 远程应用缓存（Android 侧入口）。
 *
 * 实现位于公共端 [RemoteAppsCacheCore]。
 */
internal object RemoteAppsCache {
    /** 缓存远程应用列表。 */
    suspend fun cacheRemoteAppList(
        apps: Map<String, String>,
        deviceUuid: String,
    ) {
        RemoteAppsCacheCore.cache(apps, deviceUuid)
    }
}
