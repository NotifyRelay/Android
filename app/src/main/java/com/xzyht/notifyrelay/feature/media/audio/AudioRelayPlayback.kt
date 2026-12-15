package com.xzyht.notifyrelay.feature.media.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.core.NativeCore
import kotlin.math.abs

/**
 * 接收方向（`recv`）的 PCM 播放通道。
 *
 * 按采样率与声道数创建流式 [AudioTrack]（USAGE_MEDIA / MUSIC，PCM 16-bit），
 * 缓冲取 `max(4 × 最小缓冲, 65536)` 字节；注册 Rust 音频数据回调，把收到的 PCM 写入播放器，
 * 同时统计回调帧数、前 200 采样能量与写入错误数供会话结束时输出。
 */
internal class AudioRelayPlayback {
    private companion object {
        const val TAG = "AudioRelay"
    }

    private var audioTrack: AudioTrack? = null
    private var callbackFrames = 0
    private var totalEnergy = 0L
    private var writeErrors = 0

    /** 重置本次会话的统计计数。 */
    fun resetStats() {
        callbackFrames = 0
        totalEnergy = 0L
        writeErrors = 0
    }

    /**
     * 创建并启动播放器，注册音频数据回调；回调内写入失败只计数不抛出。
     * 重复调用会创建新的 [AudioTrack] 并替换回调中的目标实例。
     */
    fun open(
        sampleRate: Int,
        channels: Int,
    ) {
        val channelConfig =
            if (channels == 2) {
                AudioFormat.CHANNEL_OUT_STEREO
            } else {
                AudioFormat.CHANNEL_OUT_MONO
            }
        val minBuffer =
            AudioTrack.getMinBufferSize(
                sampleRate,
                channelConfig,
                AudioFormat.ENCODING_PCM_16BIT,
            )
        val bufferSize = (minBuffer * 4).coerceAtLeast(65536)
        audioTrack =
            AudioTrack
                .Builder()
                .setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                ).setAudioFormat(
                    AudioFormat
                        .Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(channelConfig)
                        .build(),
                ).setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        audioTrack?.play()

        NativeCore.registerAudioDataCallback { pcmData, _, _ ->
            callbackFrames++
            totalEnergy += pcmData.take(200).sumOf { abs(it.toInt()) }
            try {
                val ret = audioTrack?.write(pcmData, 0, pcmData.size)
                if (ret != null && ret < 0) writeErrors++
            } catch (_: Exception) {
                writeErrors++
            }
        }
    }

    /** 停止并释放播放器；释放异常只记日志。 */
    fun release() {
        try {
            audioTrack?.stop()
        } catch (_: Exception) {
        }
        try {
            audioTrack?.release()
        } catch (_: Exception) {
        }
        audioTrack = null
    }

    /** 输出本次会话的回调帧数、平均能量与写入错误数。 */
    fun logSessionStats() {
        val avgEnergy = if (callbackFrames > 0) totalEnergy / callbackFrames else 0L
        Logger.i(TAG, "会话结束: callbackFrames=$callbackFrames, avgEnergy=$avgEnergy, writeErrors=$writeErrors")
    }
}
