package com.xzyht.notifyrelay.domain.feature.device.model

import androidx.collection.LruCache

/**
 * uuid → displayName 的全局只读缓存，供 UI 与业务层按 uuid 反查显示名。
 *
 * 缓存为纯展示用途的弱一致副本：core 快照中的名称为空时用它兜底，
 * 不参与任何连接/认证判定；容量 500 条，按最近最少使用淘汰。
 */
object DeviceNameCache {
    private const val CACHE_MAX_ENTRIES = 500

    private val globalDeviceNameCache = LruCache<String, String>(CACHE_MAX_ENTRIES)

    @Synchronized
    fun updateGlobalDeviceName(
        uuid: String,
        displayName: String,
    ) {
        globalDeviceNameCache.put(uuid, displayName)
    }

    @Synchronized
    fun getDisplayNameByUuid(uuid: String?): String {
        if (uuid == null) return "未知设备"
        if (uuid == "本机") return "本机"
        return globalDeviceNameCache.get(uuid) ?: uuid
    }
}
