package com.xzyht.notifyrelay.desktop.platform.scrcpy

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.desktop.overlay.feature.DesktopPollingLoop
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.collections.iterator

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
 * 状态发布与监听器由 [DesktopAdbStatusTracker] 承担，自动建立无线 adb 由 [DesktopAdbAutoConnector] 承担，
 * 调用方直接使用这两个协作者；已配对设备的 IP 提供者登记在 [DesktopAdbAutoConnector]。
 */
internal object DesktopAdbService {
    private const val TAG = "DesktopAdbService"

    /** 设备表轮询间隔（毫秒）：adb devices 是轻量进程调用，间隔过短会持续拉起进程。 */
    private const val POLL_INTERVAL_MS = 2_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val poller = DesktopPollingLoop(TAG, POLL_INTERVAL_MS) { pollOnce() }

    /** 上一次轮询的设备表：序列号 → 设备。 */
    @Volatile
    private var lastDevices: Map<String, DesktopAdbRunner.Device> = emptyMap()

    /** 上一轮读到的 AndroidId：序列号 → 设备 UUID，仅在线设备保留。 */
    private val androidIdCache = ConcurrentHashMap<String, String>()

    /** 服务是否在运行。 */
    val isRunning: Boolean get() = poller.isRunning

    /** 当前设备表快照。 */
    fun devices(): List<DesktopAdbRunner.Device> = lastDevices.values.toList()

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
        if (isRunning) return
        Logger.i(TAG, "启动 adb 常驻服务")
        // tcpip 后的监控重建由解析器回调触发（对齐 Windows restartAdbClient 回调注入）
        DesktopAdbDeviceResolver.setRestartMonitor { restart() }
        startServer()
        poller.start()
    }

    /** 停止常驻服务；不会关闭系统 adb server，避免影响同机其它 adb 使用者。 */
    fun stop() {
        poller.stop { Logger.i(TAG, "停止 adb 常驻服务") }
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
        DesktopAdbAutoConnector.handleAdded(adbPath, previous, bySerial, androidIds)
        DesktopAdbAutoConnector.handleRemoved(previous, bySerial)
        DesktopAdbStatusTracker.publish(bySerial, androidIds)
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

    /** 当前配置的 adb 路径；每次读取以便运行期改配置即时生效。 */
    private fun adbPath(): String = DesktopScrcpyToolPaths.adbPath()
}
