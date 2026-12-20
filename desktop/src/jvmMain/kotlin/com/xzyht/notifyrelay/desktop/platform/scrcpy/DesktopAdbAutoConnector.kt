package com.xzyht.notifyrelay.desktop.platform.scrcpy

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.data.config.ScrcpySettingsStore
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpyDefaults
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * 按设备配置自动建立无线 adb。
 *
 * 两条触发路径共用观察窗口与冷却判断：
 * - USB 设备刚上线时，清除该设备的无线失败冷却，延迟观察窗口后确认 USB 仍在线再建立；
 * - 握手触发时，先确认无线 adb 未在线，延迟后二次确认冷却与开关再建立。
 * 建立统一委托 [DesktopAdbDeviceResolver.ensureWireless]，失败进入冷却。
 */
internal object DesktopAdbAutoConnector {
    private const val TAG = "DesktopAdbService"

    /** 握手触发无线 adb 前的观察窗口（毫秒），与 Windows 端 TryConnectTcp 同值。 */
    private const val HANDSHAKE_OBSERVE_MS = 5_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 已配对设备 IP 提供者：设备 UUID → IP；由 [DesktopAdbService] 在装配时登记。 */
    @Volatile
    private var ipProvider: (String) -> String? = { null }

    private fun adbPath(): String = DesktopScrcpyToolPaths.adbPath()

    /** 登记已配对设备的 IP 提供者；未登记时自动连接直接跳过。 */
    fun setIpProvider(provider: (String) -> String?) {
        ipProvider = provider
    }

    /**
     * 新上线设备：USB 清除冷却，按配置自动建立无线 adb。
     *
     * @param adbPath 本次轮询使用的 adb 可执行文件
     * @param previous 上一轮设备表
     * @param current 本轮设备表
     * @param androidIds 本轮解析出的 AndroidId 表
     */
    fun handleAdded(
        adbPath: String,
        previous: Map<String, DesktopAdbRunner.Device>,
        current: Map<String, DesktopAdbRunner.Device>,
        androidIds: Map<String, String>,
    ) {
        for ((serial, device) in current) {
            if (!device.isOnline) continue
            val before = previous[serial]
            if (before != null && before.isOnline) continue
            Logger.i(TAG, "adb 设备上线: " + serial + " (wireless=" + device.isWireless + ")")
            if (device.isWireless) continue
            // USB 上线：清除该设备的无线失败冷却，并按设备配置自动建立无线 adb
            val uuid = androidIds[serial] ?: continue
            DesktopAdbDeviceResolver.clearCooldown(uuid)
            autoConnectForUsb(adbPath, uuid, serial)
        }
    }

    /** 已下线设备：记录日志。 */
    fun handleRemoved(
        previous: Map<String, DesktopAdbRunner.Device>,
        current: Map<String, DesktopAdbRunner.Device>,
    ) {
        for (serial in previous.keys) {
            if (!current.containsKey(serial)) {
                Logger.i(TAG, "adb 设备下线: " + serial)
            }
        }
    }

    /**
     * 为刚上线的 USB 设备按配置自动建立无线 adb。
     *
     * 与 Windows 端 `WirelessAdbConnector.TryEnableForUsbDeviceAsync` 同口径：
     * 仅在设备级「自动建立无线 adb」开启且能取得该设备的 IP 时动作；
     * 建立过程幂等，失败进入冷却，由 USB 重新连接或手动解析清除。
     */
    private fun autoConnectForUsb(
        adbPath: String,
        deviceUuid: String,
        usbSerial: String,
    ) {
        val settings = ScrcpySettingsStore.load(deviceUuid)
        if (!settings.adbAutoConnect) {
            Logger.d(TAG, "自动建立无线 adb 未开启: " + deviceUuid)
            return
        }
        val host = ipProvider(deviceUuid).orEmpty().trim()
        if (host.isBlank()) {
            Logger.d(TAG, "未能取得设备 IP，跳过自动建立无线 adb: " + deviceUuid)
            return
        }
        scope.launch {
            // 观察窗口：握手与 adb 插入的时间差内设备可能已离线，延迟后再确认 USB 仍在线
            delay(HANDSHAKE_OBSERVE_MS.milliseconds)
            if (DesktopAdbDeviceResolver.isCoolingDown(deviceUuid)) return@launch
            if (!DesktopAdbRunner.isOnline(adbPath, usbSerial)) {
                Logger.d(TAG, "观察窗口内 USB 设备已离线，取消自动建立无线 adb: " + usbSerial)
                return@launch
            }
            val ok =
                DesktopAdbDeviceResolver.ensureWireless(
                    adbPath = adbPath,
                    deviceUuid = deviceUuid,
                    host = host,
                    tcpipEnabled = settings.adbTcpipModeEnabled,
                )
            Logger.i(TAG, "自动建立无线 adb: device=" + deviceUuid + ", host=" + host + ", ok=" + ok)
        }
    }

    /**
     * 握手触发：设备配对连接建立后按配置尝试无线 adb。
     *
     * 与 Windows 端 `AdbTcpReconnector.TryConnectTcp` 同口径：
     * 先取该设备的 IP，已在线则跳过，延迟观察窗口后再次确认配置与冷却再建立。
     *
     * @param deviceUuid 已建立连接的设备 UUID
     */
    fun onDeviceConnected(deviceUuid: String) {
        if (deviceUuid.isBlank()) return
        val host = ipProvider(deviceUuid).orEmpty().trim()
        if (host.isBlank()) {
            Logger.d(TAG, "握手触发：设备无可用 IP，跳过无线 adb: " + deviceUuid)
            return
        }
        if (!ScrcpySettingsStore.load(deviceUuid).adbAutoConnect) {
            Logger.d(TAG, "握手触发：自动建立无线 adb 未开启，跳过: " + deviceUuid)
            return
        }
        val adbPath = adbPath()
        if (adbPath.isBlank()) return
        scope.launch {
            if (DesktopAdbRunner.isOnline(adbPath, host + ":" + ScrcpyDefaults.ADB_PORT)) {
                Logger.d(TAG, "握手触发：无线 adb 已在线，跳过: " + host)
                return@launch
            }
            delay(HANDSHAKE_OBSERVE_MS.milliseconds)
            // 延迟期间可能已进入冷却或关闭开关，二次确认
            if (DesktopAdbDeviceResolver.isCoolingDown(deviceUuid)) return@launch
            if (!ScrcpySettingsStore.load(deviceUuid).adbAutoConnect) return@launch
            val settings = ScrcpySettingsStore.load(deviceUuid)
            DesktopAdbDeviceResolver.ensureWireless(
                adbPath = adbPath,
                deviceUuid = deviceUuid,
                host = host,
                tcpipEnabled = settings.adbTcpipModeEnabled,
            )
        }
    }
}
