package com.xzyht.notifyrelay.desktop.platform.scrcpy

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.data.config.ScrcpySettingsStore
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpySettings
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.ScrcpyConnectedTarget
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.ScrcpyDeviceCapabilities
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.ScrcpyEncoderLists
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.ScrcpyEndpoint
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.ScrcpySessionPort
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.ScrcpySessionSnapshot
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.GlobalSelectedDeviceHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** scrcpy 列表查询的超时（毫秒）。 */
private const val LIST_TIMEOUT_MS = 20_000L

/** `--list-encoders` 输出中的视频编码器行；末尾的 vendor 标记与别名后缀可省略。 */
private val VIDEO_ENCODER_REGEX =
    Regex("""--video-codec=(\S+)\s+--video-encoder=(\S+)\s+\((hw|sw)\)(\s+\[vendor])?(?:\s+\(alias for (\S+)\))?""")

/** `--list-encoders` 输出中的音频编码器行；末尾的 vendor 标记与别名后缀可省略。 */
private val AUDIO_ENCODER_REGEX =
    Regex("""--audio-codec=(\S+)\s+--audio-encoder=(\S+)\s+\((hw|sw)\)(\s+\[vendor])?(?:\s+\(alias for (\S+)\))?""")

/** `--list-camera-sizes` 输出中的分辨率。 */
private val CAMERA_SIZE_REGEX = Regex("""\b([1-9][0-9]{1,4}x[1-9][0-9]{1,4})\b""")

/**
 * 桌面端投屏会话端口。
 *
 * 会话由外部 scrcpy 可执行文件承载，每台设备一个独立进程窗口：启动编排走 [DesktopScrcpyLauncher]，
 * 进程查询与停止直连 [DesktopScrcpyProcessRegistry]，工具路径取 [DesktopScrcpyToolPaths]；
 * adb 连接与在线状态取 [DesktopAdbService] 与 [DesktopAdbStatusTracker]，页面不经此端口发起连接。
 * 目标设备取 [GlobalSelectedDeviceHolder] 的当前选中项。
 *
 * 无线调试配对、全屏投屏页与桌面快捷方式在桌面端没有对应能力，保持端口默认行为。
 *
 * 画面尺寸与编解码器名由 scrcpy 进程自身渲染，调用方取不到：会话快照的宽高为 0、
 * 编解码器名为空串，表示未知。
 */
internal object DesktopScrcpySessionPort : ScrcpySessionPort {
    private const val TAG = "DesktopScrcpyPort"

    /** 本端口启动的会话序列号；null 表示本端口未启动过会话。 */
    @Volatile
    private var activeSerial: String? = null

    /** 本端口启动的会话设备名，供 [sessionSnapshot] 展示。 */
    @Volatile
    private var activeDeviceName: String = ""

    /**
     * 返回当前 adb 连接状态。
     *
     * 桌面端 adb 已由常驻服务保持，本方法不发起连接：有选中设备时取该设备的在线状态，
     * 未选中设备时取设备表是否有在线设备。
     */
    override suspend fun connect(endpoint: ScrcpyEndpoint): Boolean = isAdbConnected()

    /** 桌面端断开 adb 会终止常驻服务，页面不得触发；本方法不动作。 */
    override suspend fun disconnect() = Unit

    /**
     * 当前是否有可用的 adb 连接。
     *
     * 取 [DesktopAdbService] 的常驻服务状态与设备表：服务未运行时为 false；
     * 有选中设备时按该设备的 AndroidId 匹配结果判定，否则按设备表是否存在在线设备判定。
     */
    override suspend fun isAdbConnected(): Boolean {
        Logger.i(TAG, "isAdbConnected 开始, thread=" + Thread.currentThread().name + ", serviceRunning=" + DesktopAdbService.isRunning)
        if (!DesktopAdbService.isRunning) return false
        val uuid = GlobalSelectedDeviceHolder.selectedDevice?.uuid
        if (uuid != null) return DesktopAdbStatusTracker.pairedStatus()[uuid] == true
        return DesktopAdbService.devices().any { it.isOnline }
    }

    /** 连接巡检：读取常驻服务的当前设备表，不额外发起 adb 命令。 */
    override suspend fun keepAlive(): Boolean = isAdbConnected()

    /**
     * 当前已建立 adb 连接的设备列表。
     *
     * 取常驻服务最近一轮轮询的设备表，只保留在线项；展示名优先用型号，缺失时用序列号。
     */
    override suspend fun connectedTargets(): List<ScrcpyConnectedTarget> {
        if (!DesktopAdbService.isRunning) return emptyList()
        return DesktopAdbService
            .devices()
            .filter { it.isOnline }
            .map { device ->
                ScrcpyConnectedTarget(
                    label = device.model.ifBlank { device.serial },
                    endpoint = ScrcpyEndpoint(device.serial, device.port),
                )
            }
    }

    /** 无线调试配对端口在桌面端没有对应能力，恒为 null。 */
    override suspend fun discoverPairingPort(includeLanDevices: Boolean): ScrcpyEndpoint? = null

    /** 无线调试连接端口在桌面端没有对应能力，恒为 null。 */
    override suspend fun discoverConnectPort(includeLanDevices: Boolean): ScrcpyEndpoint? = null

    /** 配对走 NotifyRelay 自身协议，不经 adb 无线调试；恒为 false。 */
    override suspend fun pair(
        host: String,
        port: Int,
        code: String,
    ): Boolean = false

    /**
     * 选中设备的型号与能力。
     *
     * 仅在已有 adb 连接时读取：连接状态取 [isAdbConnected]，序列号取 [DesktopAdbService] 的
     * 设备表，本方法不建立 adb 连接。随后经 adb `getprop` 读取型号与 API 级别：音频转发要求
     * API 30 及以上，摄像头镜像要求 31 及以上。
     *
     * @return 型号与能力；未选中设备、无 adb 连接、取不到序列号或属性读取失败时为 null
     */
    override suspend fun deviceCapabilities(): ScrcpyDeviceCapabilities? {
        val device = GlobalSelectedDeviceHolder.selectedDevice ?: return null
        if (!isAdbConnected()) return null
        val serial = DesktopAdbService.serialOf(device.uuid) ?: return null
        return withContext(Dispatchers.IO) {
            val adbPath = DesktopScrcpyToolPaths.adbPath()
            val model = DesktopAdbRunner.shell(adbPath, serial, "getprop ro.product.model").orEmpty().trim()
            val sdk =
                DesktopAdbRunner
                    .shell(adbPath, serial, "getprop ro.build.version.sdk")
                    .orEmpty()
                    .trim()
                    .toIntOrNull()
            if (model.isEmpty() || sdk == null) return@withContext null
            ScrcpyDeviceCapabilities.of(model = model, sdkInt = sdk)
        }
    }

    /**
     * 启动选中设备的投屏。
     *
     * 入参配置先写回该设备的持久化配置，再由 [DesktopScrcpyLauncher] 按同一份配置拉起外部进程。
     *
     * @return 进程是否已拉起；未选中设备、未配置 scrcpy 或解析不到 adb 序列号时为 false
     */
    override fun startSession(settings: ScrcpySettings): Boolean {
        val device = GlobalSelectedDeviceHolder.selectedDevice
        if (device == null) {
            Logger.w(TAG, "未选中设备，无法启动投屏")
            return false
        }
        ScrcpySettingsStore.save(device.uuid, settings)
        // 启动前先解析序列号：进程表里可能残留该设备其它入口拉起的进程，按进程句柄反推不可靠
        val serial =
            DesktopAdbDeviceResolver.resolveOnlineSerial(
                DesktopScrcpyToolPaths.adbPath(),
                device.uuid,
                device.displayName,
            )
        if (!DesktopScrcpyLauncher.launch(device.uuid, device.displayName, device.ip)) return false
        activeDeviceName = device.displayName
        activeSerial = serial?.takeIf { DesktopScrcpyProcessRegistry.isRunning(it) }
        return true
    }

    /** 停止投屏：先停本端口启动的进程，否则按选中设备停止该设备登记的全部进程。 */
    override fun stopSession() {
        val serial = activeSerial
        if (serial != null) {
            DesktopScrcpyProcessRegistry.stop(serial)
            activeSerial = null
            return
        }
        val device = GlobalSelectedDeviceHolder.selectedDevice ?: return
        DesktopScrcpyLauncher.stopByDeviceUuid(device.uuid, device.displayName, device.ip)
    }

    /** 会话是否在运行：本进程内任一入口为该设备拉起的 scrcpy 进程都计入。 */
    override fun isSessionRunning(): Boolean {
        Logger.i(TAG, "isSessionRunning 开始, thread=" + Thread.currentThread().name)
        val serial = activeSerial
        if (serial != null) {
            if (DesktopScrcpyProcessRegistry.isRunning(serial)) return true
            activeSerial = null
        }
        val uuid = GlobalSelectedDeviceHolder.selectedDevice?.uuid ?: return false
        return DesktopScrcpyProcessRegistry.registeredSerials(uuid).any { DesktopScrcpyProcessRegistry.isRunning(it) }
    }

    /**
     * 会话快照；未运行时为 null。
     *
     * 外部进程不出画面尺寸与编解码器名，宽高固定为 0、编解码器名为空串，界面按未知展示。
     */
    override fun sessionSnapshot(): ScrcpySessionSnapshot? {
        Logger.i(TAG, "sessionSnapshot 开始, thread=" + Thread.currentThread().name)
        if (!isSessionRunning()) return null
        val name = activeDeviceName.ifBlank { GlobalSelectedDeviceHolder.selectedDevice?.displayName.orEmpty() }
        return ScrcpySessionSnapshot(
            deviceName = name,
            width = 0,
            height = 0,
            codecLabel = "",
        )
    }

    /**
     * 选中设备可用的编码器。
     *
     * 仅在已有 adb 连接时查询：未连接、未选中设备、未配置 scrcpy 可执行文件或命令失败时抛
     * [IllegalStateException]，查询前不建立 adb 连接。执行 `scrcpy --list-encoders` 并解析其输出。
     */
    override suspend fun listEncoders(): ScrcpyEncoderLists =
        withContext(Dispatchers.IO) {
            val output = runListOption("--list-encoders", "设备未连接，无法查询编码器列表")
            val video = linkedMapOf<String, String>()
            val audio = linkedMapOf<String, String>()
            VIDEO_ENCODER_REGEX.findAll(output).forEach { match ->
                video.putIfAbsent(match.groupValues[2], match.groupValues[3])
            }
            AUDIO_ENCODER_REGEX.findAll(output).forEach { match ->
                audio.putIfAbsent(match.groupValues[2], match.groupValues[3])
            }
            ScrcpyEncoderLists(
                videoEncoders = video.keys.toList(),
                audioEncoders = audio.keys.toList(),
                videoEncoderTypes = video,
                audioEncoderTypes = audio,
            )
        }

    /**
     * 选中设备摄像头支持的分辨率，按宽度从大到小排列。
     *
     * 执行 `scrcpy --list-camera-sizes` 并解析其输出；查询前提与失败条件同 [listEncoders]。
     */
    override suspend fun listCameraSizes(): List<String> =
        withContext(Dispatchers.IO) {
            val output = runListOption("--list-camera-sizes", "设备未连接，无法查询摄像头尺寸")
            CAMERA_SIZE_REGEX
                .findAll(output)
                .map { it.groupValues[1] }
                .toSet()
                .sortedByDescending { it.substringBefore('x').toIntOrNull() ?: 0 }
        }

    /**
     * 执行一条 scrcpy 列表查询并返回输出。
     *
     * 先确认已有 adb 连接并取 [DesktopAdbService] 在线设备表里的序列号，再取 scrcpy 可执行文件；
     * 不调用会建立无线 adb 或启用 tcpip 的解析入口。
     *
     * @param option 列表选项，如 `--list-encoders`
     * @param disconnectedMessage 当前没有 adb 连接时抛出的异常文案
     * @return 进程的标准输出与错误输出
     */
    private suspend fun runListOption(
        option: String,
        disconnectedMessage: String,
    ): String {
        val device = GlobalSelectedDeviceHolder.selectedDevice ?: throw IllegalStateException("未选中设备")
        if (!isAdbConnected()) throw IllegalStateException(disconnectedMessage)
        val serial = DesktopAdbService.serialOf(device.uuid) ?: throw IllegalStateException(disconnectedMessage)
        val executable = DesktopScrcpyToolPaths.requireScrcpy()
        val command = listOf(executable.absolutePath, "-s", serial, option)
        Logger.d(TAG, "scrcpy 列表查询: " + command.joinToString(" "))
        val process = ProcessBuilder(command).redirectErrorStream(true).start()
        process.outputStream.close()
        val output = StringBuilder()
        val reader =
            Thread({
                runCatching {
                    process.inputStream.bufferedReader().forEachLine { line ->
                        synchronized(output) { output.appendLine(line) }
                    }
                }
            }, "scrcpy-list").apply {
                isDaemon = true
                start()
            }
        val finished = process.waitFor(LIST_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        if (!finished) {
            process.destroy()
            throw IllegalStateException("scrcpy 列表查询超时：" + option)
        }
        reader.join(1000)
        val text = synchronized(output) { output.toString() }
        if (process.exitValue() != 0) {
            throw IllegalStateException(
                "scrcpy 列表查询失败：" +
                    text
                        .lineSequence()
                        .firstOrNull()
                        .orEmpty()
                        .ifBlank { option },
            )
        }
        return text
    }
}
