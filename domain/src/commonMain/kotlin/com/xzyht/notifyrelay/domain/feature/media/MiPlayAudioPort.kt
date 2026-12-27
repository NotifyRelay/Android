package com.xzyht.notifyrelay.domain.feature.media

import kotlinx.coroutines.flow.StateFlow

/** 发现到的 MiPlay 目标。 */
data class MiPlayDeviceInfo(
    val id: String,
    val name: String,
    val kind: MiPlayDeviceKind,
    val ip: String,
    val controlPort: Int,
    val protocol: MiPlayProtocol,
)

/** 发现到的音频设备类型。 */
enum class MiPlayDeviceKind { SPEAKER, TELEVISION, DISPLAY_SPEAKER, TABLET, VEHICLE, RENDERER, UNKNOWN }

/** 音频承载体协议。 */
enum class MiPlayProtocol { MIPLAY, MI_CONNECT, AIRPLAY, DLNA, UNKNOWN }

/** 接收端当前阶段。 */
enum class MiPlayReceiverStage {
    UNKNOWN,
    STARTING,
    RECEIVER_READY,
    TRANSPORT_CONNECTED,
    SECURE_CHANNEL_ESTABLISHED,
    IDENTITY_EXCHANGED,
    CAPABILITIES_EXCHANGED,
    MEDIA_SESSION_ESTABLISHED,
    TRANSPORT_DISCONNECTED,
}

/** 协商后的发送音频格式。 */
data class MiPlayFormatInfo(
    val codec: String,
    val sampleRate: Int,
    val channels: Int,
    val bitsPerSample: Int,
)

/** 接收端对外可观察状态。 */
data class MiPlayReceiverInfo(
    val stage: MiPlayReceiverStage,
    val protocol: MiPlayProtocol,
    val connected: Boolean,
    val playable: Boolean,
    val playing: Boolean,
    val sessionActive: Boolean,
    val outputSuspended: Boolean,
    val sourceName: String?,
    val remote: String?,
    val trackId: String?,
    val title: String?,
    val artist: String?,
    val album: String?,
    val artwork: String?,
    val durationMs: Long,
    val positionMs: Long,
    val volume: Int,
)

/** MiPlay 音频页面所需状态。 */
data class MiPlayState(
    val phase: MiPlayPhase,
    val devices: List<MiPlayDeviceInfo>,
    val selectedDeviceId: String?,
    val format: MiPlayFormatInfo?,
    val receiver: MiPlayReceiverInfo?,
    val lastErrorCode: String?,
    val lastErrorMessage: String?,
    val droppedAudioChunks: Long,
) {
    val lastError: String?
        get() = lastErrorMessage?.takeIf { it.isNotBlank() }
}

/** 接收端媒体控制动作。 */
enum class MiPlayControlAction { TOGGLE, PAUSE, RESUME, PREVIOUS, NEXT, SEEK }

/** MiPlay 会话阶段。 */
enum class MiPlayPhase { IDLE, DISCOVERING, CONNECTING, STREAMING, RECEIVING, STOPPING, ERROR }

/**
 * MiPlay 音频端口。
 *
 * 发现、发送、接收与接收端控制均经本端口。平台差异由 [canSend]、[canReceive] 与
 * Android 捕获授权钩子表达；界面只读取 [updates] 和 [snapshot]。
 */
interface MiPlayAudioPort {
    /** 状态变化流。 */
    val updates: StateFlow<MiPlayState>

    /** 当前状态快照。 */
    fun snapshot(): MiPlayState

    /** 从平台实现重新读取并发布当前状态。 */
    fun refresh()

    /** 当前平台是否支持发送本机音频。 */
    val canSend: Boolean

    /** 当前平台是否支持作为 MiPlay 接收端。 */
    val canReceive: Boolean

    /** Android 屏幕捕获授权请求回调；桌面端保持为空。 */
    var onRequestMediaProjection: (() -> Unit)?

    /** 开始发现 MiPlay 目标。 */
    fun startDiscovery()

    /** 停止发现。 */
    fun stopDiscovery()

    /** 开始向选定 MiPlay 设备发送并保存该设备快照；返回立即失败原因，成功或等待授权时返回 null。 */
    fun startSend(device: MiPlayDeviceInfo): String?

    /** 屏幕捕获授权就绪后启动挂起的发送。 */
    fun startPendingSend()

    /** 停止发送侧采集。 */
    fun stopSendCapture()

    /** 停止发送并释放资源。 */
    fun stopSend()

    /** 启动接收端；返回立即失败原因。 */
    fun startReceive(): String?

    /** 停止接收端并撤销局域网通告。 */
    fun stopReceive()

    /** 向媒体来源转发控制动作。 */
    fun control(
        action: MiPlayControlAction,
        positionMs: Long = 0L,
    ): String?

    /** 设置接收端音量。 */
    fun setReceiveVolume(percent: Int): String?

    /** 挂起接收端输出。 */
    fun suspendOutput()

    /** 恢复接收端输出。 */
    fun resumeOutput()

    /** 清理当前屏幕投影。 */
    fun cleanupMediaProjection()
}

/** [MiPlayAudioPort] 的注册点。 */
object MiPlayAudioPortRegistry {
    @Volatile
    var current: MiPlayAudioPort? = null
        private set

    fun install(port: MiPlayAudioPort) {
        current = port
    }
}

/** 空状态，平台端口初始化前用于界面占位。 */
val EMPTY_MIPLAY_STATE =
    MiPlayState(
        phase = MiPlayPhase.IDLE,
        devices = emptyList(),
        selectedDeviceId = null,
        format = null,
        receiver = null,
        lastErrorCode = null,
        lastErrorMessage = null,
        droppedAudioChunks = 0L,
    )
