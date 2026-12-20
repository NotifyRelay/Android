package com.xzyht.notifyrelay.desktop.platform.scrcpy

import com.xzyht.notifyrelay.base.log.Logger
import java.util.concurrent.ConcurrentHashMap

/**
 * 已配对设备的 adb 在线状态表与订阅回调。
 *
 * 状态由 [DesktopAdbService] 每轮按在线设备及其 AndroidId 汇总写入；
 * 值变化时按快照广播给监听器，单个监听器抛异常只记录日志，不影响其余监听器。
 */
internal object DesktopAdbStatusTracker {
    private const val TAG = "DesktopAdbService"

    /** 设备 UUID → 是否已有在线 adb 连接（AndroidId 精确匹配）。 */
    @Volatile
    private var pairedStatus: Map<String, Boolean> = emptyMap()

    /** 已配对设备的 adb 状态回调：设备 UUID → 是否有在线 adb 连接。 */
    private val listeners = ConcurrentHashMap.newKeySet<(Map<String, Boolean>) -> Unit>()

    /** 已配对设备的 adb 连接状态快照：设备 UUID → 是否有在线 adb 连接。 */
    fun pairedStatus(): Map<String, Boolean> = pairedStatus

    /** 登记 adb 状态回调；返回注销句柄。 */
    fun observe(listener: (Map<String, Boolean>) -> Unit): AutoCloseable {
        listeners.add(listener)
        listener(pairedStatus)
        return AutoCloseable { listeners.remove(listener) }
    }

    /** 按设备 AndroidId 汇总 adb 连接状态，状态变化时广播。 */
    fun publish(
        devices: Map<String, DesktopAdbRunner.Device>,
        androidIds: Map<String, String>,
    ) {
        val status =
            devices.values
                .filter { it.isOnline }
                .mapNotNull { device -> androidIds[device.serial]?.let { it to true } }
                .toMap()
        if (status == pairedStatus) return
        pairedStatus = status
        notifyListeners()
    }

    private fun notifyListeners() {
        val snapshot = pairedStatus
        listeners.forEach { listener ->
            runCatching { listener(snapshot) }
                .onFailure { Logger.w(TAG, "adb 状态回调失败", it) }
        }
    }
}
