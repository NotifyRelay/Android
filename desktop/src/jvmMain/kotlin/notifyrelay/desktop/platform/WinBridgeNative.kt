package notifyrelay.desktop.platform

import notifyrelay.base.log.Logger
import notifyrelay.winbridge.ffi.AudioFormat
import notifyrelay.winbridge.ffi.LocalNotification
import notifyrelay.winbridge.ffi.LogSink
import notifyrelay.winbridge.ffi.MediaSnapshot
import notifyrelay.winbridge.ffi.PcmSink
import notifyrelay.winbridge.ffi.WinBridge

/**
 * Windows 原生能力门面。
 *
 * 经 UniFFI 生成的 [WinBridge] 绑定访问子模块 `desktop/winbridge` 的动态库，
 * 提供系统媒体会话、本机通知、系统声音采集与共享目标激活。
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

    /** 是否已安装日志回调。 */
    private val logInstalled =
        java.util.concurrent.atomic
            .AtomicBoolean(false)

    /** 安装把原生记录写入 [notifyrelay.base.log.Logger] 的回调；重复调用无副作用。 */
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
        when (level) {
            1 -> Logger.e(TAG, message)
            2, 3 -> Logger.w(TAG, message)
            4 -> Logger.i(TAG, message)
            else -> Logger.d(TAG, message)
        }
    }
}
