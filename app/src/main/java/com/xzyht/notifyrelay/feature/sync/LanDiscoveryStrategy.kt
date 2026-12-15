package com.xzyht.notifyrelay.feature.sync

import android.content.Context
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.util.PermissionHelper
import com.xzyht.notifyrelay.core.NativeCore
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.feature.device.service.DeviceConnectionManager
import com.xzyht.notifyrelay.feature.device.service.system.SystemStateMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * 设备发现的启停策略。
 *
 * - 网络变化（经 [DiscoveryNetworkMonitor]）时告知 core 新 IP、重启发现、同步心跳模式，
 *   并在 IP 有效时于 1 秒后重新登记所有已配对设备的 Rust 重连目标；
 * - 心跳模式由 `discoveryEnabled` 决定：开启时持有组播锁并以本机 UUID、显示名、带符号电量、
 *   平台标识 `android` 调用 `periodicBroadcast(1, ...)`；关闭时调用 `periodicBroadcast(0)` 并释放组播锁；
 * - WLAN 直连下不主动连接历史认证设备，持续重连/发现由 Rust known_device_scanner 处理；
 *   其余网络下对已认证且离线的设备用其记忆的 IP 发起连接。
 *
 * 所有发现状态由 Rust core 持有，本类只持有组播锁与重连刷新任务。
 */
internal class LanDiscoveryStrategy(
    private val context: Context,
    private val deviceManager: DeviceConnectionManager,
    private val scope: CoroutineScope,
) {
    private companion object {
        const val TAG = "死神-Discovery"
    }

    /** 网络变化观察者；注册由设备连接总控在初始化末尾直接调用。 */
    val networkMonitor = DiscoveryNetworkMonitor(context) { updateLocalIpAndRestartDiscovery() }
    private val multicastLock = DiscoveryMulticastLock(context)
    private var reconnectRefreshJob: Job? = null

    private fun updateLocalIpAndRestartDiscovery() {
        val newIp = getLocalIpAddress()
        // 本机 IP 由 core 维护（NativeCore.getLocalIp）；此处只需告知 core 网络变化
        if (NativeCore.isReady()) {
            NativeCore.onNetworkChanged(newIp)
        }
        stopDiscovery()
        startDiscovery()
        // 网络类型变化（含 WLAN 直连切换）后同步心跳模式
        syncHeartbeatMode()

        val hasValidNetwork = newIp != "0.0.0.0" && newIp.isNotEmpty()
        if (hasValidNetwork) {
            // 网络恢复后的自动重连交由 Rust 重连状态机处理：重新登记所有认证设备，重置重试周期
            reconnectRefreshJob?.cancel()
            reconnectRefreshJob =
                scope.launch {
                    delay(1000.milliseconds)
                    deviceManager.refreshAllReconnectTargets()
                }
        }
    }

    private fun getLocalIpAddress(): String = NativeCore.getLocalIp().ifEmpty { "0.0.0.0" }

    /**
     * 同步发现与心跳模式。
     *
     * core 未就绪时跳过；任何异常只记日志。电量取带符号值（正=充电，负=放电），
     * 与 Rust 侧约定一致。
     */
    fun syncHeartbeatMode() {
        if (!NativeCore.isReady()) {
            Logger.w(TAG, "[syncHeartbeatMode] core 未就绪，跳过")
            return
        }
        try {
            Logger.i(TAG, "[syncHeartbeatMode] 开始同步心跳模式")
            val isLocked = PermissionHelper.isDeviceLocked(context)
            val isWifiDirect = networkMonitor.isWifiDirect()
            Logger.i(TAG, "[syncHeartbeatMode] isLocked=$isLocked, isWifiDirect=$isWifiDirect, discoveryEnabled=${deviceManager.discoveryEnabled}")
            // 根据开关控制 TCP 扫描发现的启停（不影响已认证设备的重连）
            if (deviceManager.discoveryEnabled) {
                // 广播收发都依赖 Wi-Fi 固件放行广播帧：先取锁再启动发现线程
                multicastLock.acquire()
                val displayName = deviceManager.localDisplayName()
                val battery = SystemStateMonitor.signedBatteryLevel(context)
                Logger.i(TAG, "[syncHeartbeatMode] 调用 periodicBroadcast 启动扫描发现: uuid=${deviceManager.uuid}, name=$displayName, battery=$battery")
                val result = NativeCore.periodicBroadcast(1, deviceManager.uuid, displayName, battery, "android")
                Logger.i(TAG, "[syncHeartbeatMode] periodicBroadcast 返回: $result")
            } else {
                // 用户关闭发现时停止扫描（已认证设备的重连由 Rust 重连状态机处理）
                Logger.i(TAG, "[syncHeartbeatMode] 发现已关闭，停止扫描")
                NativeCore.periodicBroadcast(0)
                multicastLock.release()
            }
        } catch (e: Exception) {
            Logger.e(TAG, "[syncHeartbeatMode] 异常", e)
        }
    }

    /** 停止 core 侧周期广播并释放组播锁；core 未就绪时仍释放组播锁。 */
    fun stopDiscovery() {
        if (NativeCore.isReady()) {
            NativeCore.periodicBroadcast(0)
        }
        multicastLock.release()
    }

    /** 同步心跳模式，并在非 WLAN 直连网络下连接已认证但离线的设备。 */
    fun startDiscovery() {
        syncHeartbeatMode()

        if (networkMonitor.isWifiDirect()) {
            // WLAN 直连模式下的持续重连/发现交由 Rust known_device_scanner 处理
            return
        }

        scope.launch {
            val authed = synchronized(deviceManager.authenticatedDevices) { deviceManager.authenticatedDevices.toMap() }
            for ((uuid, _) in authed) {
                if (uuid == deviceManager.uuid) continue
                val info = deviceManager.lookupDevice(uuid) ?: continue
                val ip = info.ip
                val port = info.port
                if (ip.isNotEmpty() && ip != "0.0.0.0") {
                    connectToAuthedDevice(DeviceInfo(uuid, info.displayName, ip, port))
                }
            }
        }
    }

    /** 仅对已认证且当前不在线的设备发起连接。 */
    private fun connectToAuthedDevice(device: DeviceInfo) {
        val isAuthed =
            synchronized(deviceManager.authenticatedDevices) {
                deviceManager.authenticatedDevices.containsKey(device.uuid)
            }
        val isOnline = deviceManager.devices.value[device.uuid]?.second == true
        if (isAuthed && !isOnline) {
            deviceManager.connectToDevice(device)
        }
    }
}
