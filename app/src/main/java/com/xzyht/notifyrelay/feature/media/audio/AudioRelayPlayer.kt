package com.xzyht.notifyrelay.feature.media.audio

import android.content.Context
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.core.NativeCore

/**
 * 音频中继会话控制器。
 *
 * 持有中继会话的运行状态与两个平台通道的生命周期：
 * 接收方向由 [AudioRelayPlayback] 持有 [android.media.AudioTrack] 与音频数据回调，
 * 发送方向的屏幕音频采集循环由 [AudioRelayCapture] 持有，由调用方在发送会话启动后直接驱动；
 * 两个方向都通过 [NativeCore] 的 `audioStart("recv"/"send", 23335, ...)` 打开音频流，
 * [stop] 统一结束采集、调用 `audioStop()` 并释放播放通道。
 */
class AudioRelayPlayer(
    private val context: Context,
) {
    private var isRunning = false
    private val playback = AudioRelayPlayback()

    /** 发送方向的屏幕音频采集器；只在 [start] 以 `"send"` 启动后运行。 */
    internal val capture = AudioRelayCapture(context) { isRunning }

    /**
     * 启动中继会话。
     *
     * @param direction `"recv"` 打开播放通道，`"send"` 仅打开 Rust 发送流，随后由调用方经 [capture] 采集
     * @return 已在运行、方向未知、core 未就绪或 `audioStart` 返回非 0 时返回 false，且不留下运行状态
     */
    fun start(
        direction: String,
        sampleRate: Int = 48000,
        channels: Int = 2,
        remoteUuid: String = "",
    ): Boolean {
        if (isRunning) return false
        isRunning = true
        playback.resetStats()

        when (direction) {
            "recv" -> {
                if (!NativeCore.isReady()) {
                    isRunning = false
                    return false
                }
                val ret = NativeCore.audioStart("recv", 23335, sampleRate, channels, remoteUuid)
                if (ret != 0) {
                    isRunning = false
                    return false
                }
                playback.open(sampleRate, channels)
            }
            "send" -> {
                if (!NativeCore.isReady()) {
                    isRunning = false
                    return false
                }
                val ret = NativeCore.audioStart("send", 23335, sampleRate, channels, remoteUuid)
                if (ret != 0) {
                    isRunning = false
                    return false
                }
            }
            else -> {
                Logger.w("AudioRelay", "未知音频方向: $direction")
                isRunning = false
                return false
            }
        }
        return true
    }

    /** 结束中继会话：停止采集、调用 `audioStop()`、释放播放通道并输出会话统计；可重复调用。 */
    fun stop() {
        isRunning = false
        capture.stop()
        try {
            NativeCore.audioStop()
        } catch (_: Exception) {
        }
        playback.release()
        playback.logSessionStats()
    }
}
