package com.xzyht.notifyrelay.feature.device.service

import android.content.Context
import com.xzyht.notifyrelay.core.device.service.state.OnlineDeviceRecord
import com.xzyht.notifyrelay.core.device.service.state.OnlineDevicesCache
import com.xzyht.notifyrelay.feature.scrcpy.ScrcpyShortcuts

/**
 * Android 侧在线设备缓存。
 *
 * 在公共端缓存逻辑之上补充动态快捷方式刷新（桌面端无此概念）。
 */
class AndroidOnlineDevicesCache(
    private val context: Context,
) : OnlineDevicesCache() {
    override fun onCacheUpdated(onlineDevices: List<OnlineDeviceRecord>) {
        try {
            ScrcpyShortcuts.updateDynamic(context, onlineDevices)
        } catch (_: Exception) {
        }
    }
}
