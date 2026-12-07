package com.xzyht.notifyrelay.desktop.platform.scrcpy

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.data.config.ScrcpySettingsStore
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpyDefaults
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.collections.iterator
import kotlin.time.Duration.Companion.milliseconds

/**
 * 桌面端常驻 adb 服务。
 *
 * 对齐 Windows 端 `AdbService`：
 * - 启动时执行 `adb start-server` 并保持 server 存活；
 * - 按固定间隔轮询 `adb devices -l` 维护设备表，比对上一次快照得出上线、下线与状态变化；
 * - 设备上线时若其已配对设备开启「自动建立无线 adb」，则按握手主机 IP 建立无线连接；
 * - USB 设备上线时清除该设备的无线失败冷却，允许再次尝试。
 *
 * 与 `DesktopAdbRunner` 的分工：本类只负责生命周期与编排，不直接拼接 adb 参数；
 * 单个 adb 命令的执行、超时与输出回收全部委托 [DesktopAdbRunner]。
 * 与 `DesktopAdbDeviceResolver` 的分工：解析器按需为 scrcpy 选定序列号，
 * 本类只做后台维护，两者共用同一份失败冷却，避免相互抵消。
 */
internal object DesktopAdbService {
    private const val TAG = "DesktopAdbService"

    /** 设备表轮询间隔（毫秒）：adb devices 是轻量进程调用，间隔过短会持续拉起进程。 */
    private const val POLL_INTERVAL_MS = 2_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var pollJob: Job? = null

    @Volatile
    private var running = false

    /** 上一次轮询的设备表：序列号 → 设备。 */
    @Volatile
    private var lastDevices: Map<String, DesktopAdbRunner.Device> = emptyMap()

    /** 上一轮读到的 AndroidId：序列号 → 设备 UUID，仅在线设备保留。 */
    private val androidIdCache = ConcurrentHashMap<String, String>()

    /** 已配对设备的 adb 状态回调：设备 UUID → 是否有在线 adb 连接。 */
    private val listeners = ConcurrentHashMap.newKeySet<(Map<String, Boolean>) -> Unit>()

    /** 握手触发无线 adb 前的观察窗口（毫秒），与 Windows 端 TryConnectTcp 同值。 */
    private const val HANDSHAKE_OBSERVE_MS = 5_000L

    /**
     * 已配对设备的 IP 提供者：设备 UUID → IP。
     *
     * 由设备管理侧登记，取 core 快照里的设备 IP；未登记时自动连接直接跳过。
     */
    @Volatile
    private var ipProvider: (String) -> String? = { null }

    /** 登记已配对设备的 IP 提供者。 */
    fun setIpProvider(provider: (String) -> String?) {
        ipProvider = provider
    }

    /** 设备 UUID → 是否已有在线 adb 连接（AndroidId 精确匹配）。 */
    @Volatile
    private var pairedStatus: Map<String, Boolean> = emptyMap()

    /** 服务是否在运行。 */
    val isRunning: Boolean get() = running

    /** 当前设备表快照。 */
    fun devices(): List<DesktopAdbRunner.Device> = lastDevices.values.toList()

    /** 已配对设备的 adb 连接状态快照：设备 UUID → 是否有在线 adb 连接。 */
    fun pairedAdbStatus(): Map<String, Boolean> = pairedStatus

    /**
     * 已配对设备当前使用的在线 adb 序列号。
     *
     * 只读：取最近一轮轮询得到的 AndroidId 表（仅保留在线设备），不执行 adb 命令、
     * 不建立连接、不改动失败冷却。同一设备有多条在线序列号时优先非无线序列号。
     *
     * @param deviceUuid 设备 UUID
     * @return 在线序列号；设备不在线或本轮未读到 AndroidId 时返回 null
     */
    fun serialOf(deviceUuid: String): String? {
        val serials = androidIdCache.entries.filter { it.value == deviceUuid }.map { it.key }
        if (serials.isEmpty()) return null
        return serials.firstOrNull { lastDevices[it]?.isWireless == false } ?: serials.first()
    }

    /**
     * 启动常驻服务；重复调用无副作用。
     *
     * adb 路径未配置时仍然启动轮询：用户可能在运行期补配路径，
     * 轮询时会重新读取配置并尝试拉起 server。
     */
    fun start() {
        if (running) return
        running = true
        Logger.i(TAG, "启动 adb 常驻服务")
        // tcpip 后的监控重建由解析器回调触发（对齐 Windows restartAdbClient 回调注入）
        DesktopAdbDeviceResolver.setRestartMonitor { restart() }
        startServer()
        pollJob =
            scope.launch {
                while (isActive) {
                    pollOnce()
                    delay(POLL_INTERVAL_MS.milliseconds)
                }
            }
    }

    /** 停止常驻服务；不会关闭系统 adb server，避免影响同机其它 adb 使用者。 */
    fun stop() {
        if (!running) return
        running = false
        pollJob?.cancel()
        pollJob = null
        Logger.i(TAG, "停止 adb 常驻服务")
    }

    /** 登记 adb 状态回调；返回注销句柄。 */
    fun observe(listener: (Map<String, Boolean>) -> Unit): AutoCloseable {
        listeners.add(listener)
        listener(pairedStatus)
        return AutoCloseable { listeners.remove(listener) }
    }

    /**
     * 重建监控上下文：清空上下线差分基准与 AndroidId 缓存后立即重读设备表。
     *
     * 对齐 Windows 端 `AdbService.RestartAdbClientAsync`（Cleanup → StartServer →
     * RefreshDevicesAsync）：`adb tcpip` 会重启对端 adbd，此前的设备表不再代表现状，
     * 若沿用旧基准，重启后的上下线差分与 AndroidId 缓存都会失真。
     *
     * 与 Windows 的差异：外部命令方式下没有进程内 `AdbClient` 会话需要销毁，
     * 因此不停止轮询循环，只重置基准并触发一次即时轮询。
     */
    fun restart(adbPath: String = adbPath()) {
        if (adbPath.isBlank()) return
        Logger.i(TAG, "重建 adb 监控上下文")
        lastDevices = emptyMap()
        androidIdCache.clear()
        // 用本次给定路径起 server 并重读设备表，避免沿用一个即将失效的 server 连接
        startServer(adbPath)
        scope.launch { pollOnce(adbPath) }
    }

    /**
     * 拉起 adb server（`adb start-server`）。
     *
     * 幂等：server 已运行时该命令立即返回。
     *
     * @param adbPath 目标 adb 可执行文件；默认取当前配置。传入刚保存的新路径时
     *   不能回读配置（写入与重启之间存在时序差），故由调用方显式给出。
     */
    fun startServer(adbPath: String = adbPath()): Boolean {
        if (adbPath.isBlank()) {
            Logger.d(TAG, "未配置 adb 路径，跳过 server 启动")
            return false
        }
        val result = DesktopAdbRunner.run(adbPath, listOf("start-server")) ?: return false
        if (result.exitCode != 0) {
            Logger.w(TAG, "启动 adb server 失败: " + result.stderr.trim())
            return false
        }
        Logger.i(TAG, "adb server 已就绪")
        return true
    }

    /**
     * 轮询一次设备表并处理差异。
     *
     * @param adbPath 本次使用的 adb 可执行文件；默认取当前配置
     */
    private fun pollOnce(adbPath: String = adbPath()) {
        if (adbPath.isBlank()) {
            // 运行期补配路径后需要重新拉起 server，故每次轮询都确认一次
            return
        }
        val previous = lastDevices
        val current =
            DesktopAdbRunner.devicesOrNull(adbPath)
                ?: run {
                    // 命令无法执行（路径失效、超时）：保留上一次设备表，避免误报全部下线
                    Logger.d(TAG, "adb devices 执行失败，保留上一次设备表")
                    return
                }
        val bySerial = current.associateBy { it.serial }
        lastDevices = bySerial
        val androidIds = resolveAndroidIds(adbPath, previous, bySerial)
        handleAdded(adbPath, previous, bySerial, androidIds)
        handleRemoved(previous, bySerial)
        publishStatus(bySerial, androidIds)
    }

    /**
     * 解析各在线设备的 AndroidId。
     *
     * 每个序列号每轮只读一次 `device_info.txt`：USB 自动连接与连接状态汇总共用该结果，
     * 避免同一设备在一轮内重复发起 shell 调用。已下线设备的记录随之丢弃。
     */
    private fun resolveAndroidIds(
        adbPath: String,
        previous: Map<String, DesktopAdbRunner.Device>,
        current: Map<String, DesktopAdbRunner.Device>,
    ): Map<String, String> {
        val resolved = HashMap<String, String>()
        for ((serial, device) in current) {
            if (!device.isOnline) continue
            val cached = if (previous[serial]?.isOnline == true) androidIdCache[serial] else null
            val id = cached ?: DesktopAdbRunner.androidId(adbPath, serial) ?: continue
            resolved[serial] = id
        }
        androidIdCache.clear()
        androidIdCache.putAll(resolved)
        return resolved
    }

    /** 新上线设备：USB 清除冷却，按配置自动建立无线 adb。 */
    private fun handleAdded(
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

    /** 已下线设备：记录日志并从状态表移除。 */
    private fun handleRemoved(
        previous: Map<String, DesktopAdbRunner.Device>,
        current: Map<String, DesktopAdbRunner.Device>,
    ) {
        for (serial in previous.keys) {
            if (!current.containsKey(serial)) {
                Logger.i(TAG, "adb 设备下线: " + serial)
            }
        }
    }

    /** 按设备 AndroidId 汇总 adb 连接状态并广播。 */
    private fun publishStatus(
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

    /** 当前配置的 adb 路径；每次读取以便运行期改配置即时生效。 */
    private fun adbPath(): String = DesktopScrcpyLauncher.adbPath()
}
