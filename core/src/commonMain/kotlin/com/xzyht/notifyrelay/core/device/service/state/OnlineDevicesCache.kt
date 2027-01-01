package com.xzyht.notifyrelay.core.device.service.state

import com.xzyht.notifyrelay.base.util.json.appJson
import com.xzyht.notifyrelay.data.AppPreferences
import com.xzyht.notifyrelay.data.PrefNamespace
import com.xzyht.notifyrelay.data.prefString
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceSnapshot
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceTypePolicy
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpyPreferenceKeys
import kotlinx.serialization.Serializable

/** 在线设备的持久化记录（供 scrcpy 等外部能力读取）。 */
@Serializable
data class OnlineDeviceRecord(
    val uuid: String,
    val displayName: String,
    val ip: String,
    val port: Int,
    val deviceType: String,
)

/**
 * 「在线且已配对设备」列表的持久化缓存。
 *
 * 该缓存是设备快照的派生产物，由 [DeviceSnapshotStore] 在每次刷新后调用；
 * 仅在内容实际变化时写存储，避免频繁 IO。
 * 平台专属副作用（如刷新动态快捷方式）经 [onCacheUpdated] 交给实现方。
 */
open class OnlineDevicesCache : OnlineDevicesCachePort {
    private var lastCacheJson: String? = null

    /** 最近一次写入的在线设备记录；供平台侧只读取用，不触发写盘。 */
    @Volatile
    private var lastOnlineDevices: List<OnlineDeviceRecord> = emptyList()

    override fun update(
        devices: Map<String, Pair<DeviceInfo, Boolean>>,
        addressable: List<DeviceSnapshot>,
    ) {
        try {
            val onlineDevices =
                addressable.mapNotNull { snapshot ->
                    val info = devices[snapshot.uuid]?.first ?: return@mapNotNull null
                    OnlineDeviceRecord(
                        uuid = info.uuid,
                        displayName = info.displayName,
                        ip = info.ip,
                        port = info.port,
                        deviceType = snapshot.deviceType,
                    )
                }
            val json = appJson.encodeToString(onlineDevices)

            // 只有当内容实际变化时才执行存储与平台副作用
            if (json == lastCacheJson) return
            AppPreferences.set(
                prefString(ScrcpyPreferenceKeys.ONLINE_DEVICES_CACHE, PrefNamespace.SCRCPY),
                json,
            )
            lastOnlineDevices = onlineDevices
            onCacheUpdated(onlineDevices)
            lastCacheJson = json
        } catch (_: Exception) {
        }
    }

    /**
     * 平台专属副作用；默认无操作。
     *
     * @param onlineDevices 本次写入缓存前的在线设备记录，供平台侧刷新快捷方式等派生数据
     */
    override fun onCacheUpdated(onlineDevices: List<OnlineDeviceRecord>) = Unit

    /** 当前在线设备记录快照；尚未写过缓存时为空列表。 */
    fun current(): List<OnlineDeviceRecord> = lastOnlineDevices

    /**
     * 可投屏设备：当前在线设备中排除 PC 后的候选集。
     *
     * 两端的投屏入口共用这一份筛选口径；条数上限与连接可用性由平台侧再叠。
     */
    fun mirrorTargets(): List<OnlineDeviceRecord> = lastOnlineDevices.filter { !DeviceTypePolicy.isPc(it.deviceType) }
}
