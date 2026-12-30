package com.xzyht.notifyrelay.desktop.platform

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.desktop.platform.device.PowerSnapshot
import com.xzyht.notifyrelay.winbridge.ffi.AudioFormat
import com.xzyht.notifyrelay.winbridge.ffi.KeyEventSink
import com.xzyht.notifyrelay.winbridge.ffi.LocalNotification
import com.xzyht.notifyrelay.winbridge.ffi.LogSink
import com.xzyht.notifyrelay.winbridge.ffi.MediaKey
import com.xzyht.notifyrelay.winbridge.ffi.MediaSnapshot
import com.xzyht.notifyrelay.winbridge.ffi.PcmSink
import com.xzyht.notifyrelay.winbridge.ffi.PowerStatusSink
import com.xzyht.notifyrelay.winbridge.ffi.WinBridge
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Windows 原生能力门面。
 *
 * 经 UniFFI 生成的 [WinBridge] 绑定访问子模块 `desktop/winbridge` 的动态库，
 * 提供系统媒体会话与控制、本机通知、系统声音采集、电源状态、会话锁屏与键盘钩子。
 *
 * 原生库不可用时 [available] 为 false，各方法返回空结果，不抛异常；
 * 单次调用的失败只记日志，不向上传播——调用方按「本轮无数据」处理。
 */
internal object WinBridgeNative {
    private const val TAG = "WinBridge"

    /** 原生入口；库加载失败或绑定校验不通过时为 null。 */
    private val bridge: WinBridge? by lazy {
        runCatching { WinBridge() }
            .onFailure { Logger.w(TAG, "原生库加载失败: " + it.message) }
            .getOrNull()
    }

    /** 原生库是否可用。 */
    val available: Boolean get() = bridge != null

    /**
     * 读取当前本机媒体会话。
     *
     * @return 会话快照；无会话或读取失败时为 null
     */
    fun mediaSnapshot(): MediaSnapshot? {
        val lib = bridge ?: return null
        return runCatching { lib.mediaSnapshot() }
            .onFailure { Logger.w(TAG, "读取媒体会话失败", it) }
            .getOrNull()
    }

    /**
     * 读取当前全部本机通知。
     *
     * @return 通知列表；未授权、枚举失败或库不可用时为 null
     */
    fun listNotifications(): List<LocalNotification>? {
        val lib = bridge ?: return null
        return runCatching { lib.listNotifications() }
            .onFailure { Logger.w(TAG, "读取本机通知失败: " + it.message) }
            .getOrNull()
    }

    /**
     * 发送一条系统 Toast 提示。
     *
     * 原生库不可用或系统拒绝时返回 false，调用方据此决定是否走兜底提示。
     */
    fun showNotification(
        title: String,
        text: String,
    ): Boolean {
        val lib = bridge ?: return false
        return runCatching { lib.showNotification(title, text) }
            .onFailure { Logger.w(TAG, "发送系统通知失败: " + it.message) }
            .getOrDefault(false)
    }

    /**
     * 发送或更新一条带进度的传输通知。
     *
     * tag 相同的通知由系统覆盖，不产生多条；原生库不可用或系统拒绝时返回 false。
     */
    fun showTransferNotification(
        tag: String,
        title: String,
        text: String,
        progress: Double?,
        indeterminate: Boolean,
        valueString: String,
    ): Boolean {
        val lib = bridge ?: return false
        return runCatching {
            lib.showTransferNotification(tag, title, text, progress, indeterminate, valueString)
        }.onFailure { Logger.w(TAG, "发送传输通知失败: " + it.message) }
            .getOrDefault(false)
    }

    /**
     * 启动系统声音采集。
     *
     * @param sink 每帧 16 位小端交错 PCM 的接收者
     * @return 是否成功启动
     */
    fun startAudioCapture(sink: (ByteArray) -> Unit): Boolean {
        val lib = bridge ?: return false
        return runCatching {
            lib.startAudioCapture(
                object : PcmSink {
                    override fun onPcm(pcm: ByteArray) {
                        sink(pcm)
                    }
                },
            )
        }.onFailure { Logger.w(TAG, "启动系统声音采集失败: " + it.message) }
            .isSuccess
    }

    /** 停止系统声音采集。 */
    fun stopAudioCapture() {
        val lib = bridge ?: return
        runCatching { lib.stopAudioCapture() }
            .onFailure { Logger.w(TAG, "停止系统声音采集失败", it) }
    }

    /** 采集是否运行中。 */
    fun isAudioCapturing(): Boolean {
        val lib = bridge ?: return false
        return runCatching { lib.isAudioCapturing() }.getOrDefault(false)
    }

    /** 采集流格式；未运行时采样率与声道数均为 0。 */
    fun audioCaptureFormat(): AudioFormat? {
        val lib = bridge ?: return null
        return runCatching { lib.audioCaptureFormat() }.getOrNull()
    }

    /** 当前已连接的蓝牙设备名称列表；原生库不可用或枚举失败时为空。 */
    fun connectedBluetoothDeviceNames(): List<String> {
        val lib = bridge ?: return emptyList()
        return runCatching { lib.connectedBluetoothDeviceNames() }
            .onFailure { Logger.w(TAG, "读取已连接蓝牙设备失败", it) }
            .getOrDefault(emptyList())
    }

    /** 是否已安装日志回调。 */
    private val logInstalled =
        AtomicBoolean(false)

    /** 安装把原生记录写入 [Logger] 的回调；重复调用无副作用。 */
    fun installLogger() {
        val lib = bridge ?: return
        if (!logInstalled.compareAndSet(false, true)) return
        runCatching {
            lib.setLogSink(
                object : LogSink {
                    override fun onLog(
                        level: Int,
                        message: String,
                    ) {
                        logToPlatform(level, message)
                    }
                },
            )
        }.onFailure {
            Logger.w(TAG, "安装原生日志回调失败", it)
        }
    }

    /** 按 Rust 日志级别转发到平台日志。 */
    private fun logToPlatform(
        level: Int,
        message: String,
    ) {
        val (tag, text) = splitModuleTag(message)
        when (level) {
            1 -> Logger.e(tag, text)
            2, 3 -> Logger.w(tag, text)
            4 -> Logger.i(tag, text)
            else -> Logger.d(tag, text)
        }
    }

    /** 解析 `module=<target> <消息>`；无模块前缀时沿用 [TAG]。 */
    private fun splitModuleTag(message: String): Pair<String, String> {
        if (!message.startsWith("module=")) return TAG to message
        val end = message.indexOf(' ')
        if (end <= 0) return TAG to message
        val module = message.substring("module=".length, end).ifEmpty { TAG }
        val rest = message.substring(end + 1).ifEmpty { message }
        return module to rest
    }

    // ===== 电源状态 =====

    /**
     * 读取当前电源状态。
     *
     * @return 电量百分比与充电状态；库不可用或读取失败时为 null
     */
    fun powerStatus(): PowerSnapshot? {
        val lib = bridge ?: return null
        return runCatching { lib.powerStatus() }
            .onFailure { Logger.w(TAG, "读取电源状态失败", it) }
            .getOrNull()
            ?.let { PowerSnapshot(percent = it.percent.toInt(), charging = it.charging) }
    }

    /**
     * 启动电源状态监听。
     *
     * 回调在原生侧的独立交付线程上触发，不占用平台线程。
     *
     * @param onChanged 状态变化回调
     * @return 是否成功启动
     */
    fun startPowerWatch(onChanged: (PowerSnapshot) -> Unit): Boolean {
        val lib = bridge ?: return false
        return runCatching {
            lib.startPowerWatch(
                object : PowerStatusSink {
                    override fun onChange(
                        percent: UByte,
                        charging: Boolean,
                    ) {
                        onChanged(PowerSnapshot(percent = percent.toInt(), charging = charging))
                    }
                },
            )
        }.onFailure { Logger.w(TAG, "启动电源状态监听失败", it) }
            .isSuccess
    }

    /** 停止电源状态监听。 */
    fun stopPowerWatch() {
        val lib = bridge ?: return
        runCatching { lib.stopPowerWatch() }
            .onFailure { Logger.w(TAG, "停止电源状态监听失败", it) }
    }

    // ===== 会话锁屏 =====

    /**
     * 会话是否已锁屏。
     *
     * 库不可用时按未锁屏处理：不把未知当锁屏。
     */
    fun isSessionLocked(): Boolean {
        val lib = bridge ?: return false
        return runCatching { lib.isSessionLocked() }.getOrDefault(false)
    }

    // ===== 媒体控制 =====

    /**
     * 下发一条媒体控制指令。
     *
     * 原生侧优先对当前会话调用其控制接口，会话不支持时回退为注入系统媒体键。
     *
     * @param action 播放/暂停、上一首或下一首
     * @return 是否已交给系统
     */
    fun sendMediaControl(action: MediaKey): Boolean {
        val lib = bridge ?: return false
        return runCatching { lib.sendMediaControl(action) }
            .onFailure { Logger.w(TAG, "下发媒体控制指令失败", it) }
            .getOrDefault(false)
    }

    // ===== 键盘钩子 =====

    /**
     * 启动全局键盘监听。
     *
     * 原生侧的事件回调只入队，事件在原生侧的独立交付线程上送达本回调，
     * 系统输入路径上不经过平台线程。
     *
     * @param onKey 按键事件回调（按下与抬起），参数为物理键位标识
     * @return 是否成功启动
     */
    fun startKeyboardHook(onKey: (key: String, isDown: Boolean) -> Unit): Boolean {
        val lib = bridge ?: return false
        return runCatching {
            lib.startKeyboardHook(
                object : KeyEventSink {
                    override fun onKey(
                        key: String,
                        isDown: Boolean,
                    ) {
                        onKey(key, isDown)
                    }
                },
            )
        }.onFailure { Logger.w(TAG, "启动键盘监听失败", it) }
            .isSuccess
    }

    /** 停止键盘钩子。 */
    fun stopKeyboardHook() {
        val lib = bridge ?: return
        runCatching { lib.stopKeyboardHook() }
            .onFailure { Logger.w(TAG, "停止键盘钩子失败", it) }
    }

    /**
     * 取按键的当前锁定状态（切换键）。
     *
     * @param key 物理键位标识
     * @return 该键是否处于锁定状态
     */
    fun isKeyToggled(key: String): Boolean {
        val lib = bridge ?: return false
        return runCatching { lib.isKeyToggled(key) }.getOrDefault(false)
    }

    /**
     * 取按键的当前物理按下状态（全局异步真值）。
     *
     * @param key 物理键位标识
     * @return 该键当前是否被按下
     */
    fun isKeyAsyncDown(key: String): Boolean {
        val lib = bridge ?: return false
        return runCatching { lib.isKeyAsyncDown(key) }.getOrDefault(false)
    }
}
