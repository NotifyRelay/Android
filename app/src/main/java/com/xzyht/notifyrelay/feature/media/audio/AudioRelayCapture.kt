package com.xzyht.notifyrelay.feature.media.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.projection.MediaProjection
import androidx.core.content.ContextCompat
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.util.ToastUtils
import com.xzyht.notifyrelay.core.NativeCore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * 发送方向（`send`）的屏幕音频采集循环。
 *
 * 用 [MediaProjection] 捕获媒体/游戏/未知用途的播放音频，按 20ms 帧实时节流写入 Rust 音频通道；
 * 读取为 0（静默）时补发等长静音帧维持 RTP 流连续，读取错误时结束循环。
 * 采集只在 [AudioRelayPlayer] 已启动发送会话后运行，启动前由调用方检查会话状态与是否已在采集。
 */
internal class AudioRelayCapture(
    private val context: Context,
    private val isSessionRunning: () -> Boolean,
) {
    private companion object {
        const val TAG = "AudioRelay"
    }

    private var audioRecord: AudioRecord? = null
    private var captureJob: Job? = null

    /** 是否已有采集在运行或尚未释放。 */
    fun isActive(): Boolean = captureJob?.isActive == true || audioRecord != null

    /** 发送会话已启动且没有进行中的采集时启动屏幕音频采集；会话未启动或采集已活跃时直接返回。 */
    fun startIfIdle(
        mediaProjection: MediaProjection,
        sampleRate: Int = 48000,
        channels: Int = 2,
    ) {
        if (!isSessionRunning()) return
        if (isActive()) {
            Logger.w(TAG, "屏幕音频捕获已在运行，忽略重复启动")
            return
        }
        start(mediaProjection, sampleRate, channels)
    }

    /**
     * 启动屏幕音频采集。
     *
     * 缺少 RECORD_AUDIO 权限时提示并返回；已有采集运行或未释放时忽略重复启动。
     * 协程在 IO 调度器上按实时速率发送，结束时停止并释放自己的 [AudioRecord]。
     */
    fun start(
        mediaProjection: MediaProjection,
        sampleRate: Int,
        channels: Int,
    ) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Logger.w(TAG, "缺少 RECORD_AUDIO 权限，无法启动屏幕音频捕获")
            ToastUtils.showShortToast(context, "缺少录音权限，无法捕获屏幕声音，请在系统设置中允许")
            return
        }
        val channelConfig = if (channels == 2) AudioFormat.CHANNEL_IN_STEREO else AudioFormat.CHANNEL_IN_MONO
        val minBuffer = AudioRecord.getMinBufferSize(sampleRate, channelConfig, AudioFormat.ENCODING_PCM_16BIT)
        val bufferSize = (minBuffer * 2).coerceAtLeast(8192)

        val config =
            AudioPlaybackCaptureConfiguration
                .Builder(mediaProjection)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                .addMatchingUsage(AudioAttributes.USAGE_GAME)
                .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                .build()

        audioRecord =
            AudioRecord
                .Builder()
                .setAudioPlaybackCaptureConfig(config)
                .setAudioFormat(
                    AudioFormat
                        .Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(channelConfig)
                        .build(),
                ).setBufferSizeInBytes(bufferSize)
                .build()

        audioRecord?.startRecording()

        // 静默时补发的静音 PCM 块大小（20ms，与 Opus 帧对齐），维持 RTP 流连续
        val bytesPerFrame = sampleRate * channels * 2 * 20 / 1000
        val silenceChunk = ByteArray(bytesPerFrame)
        val buf = ByteArray(bytesPerFrame)
        val frameIntervalMs = 20L
        var nextFrameAt = 0L
        captureJob =
            CoroutineScope(Dispatchers.IO).launch {
                val record = audioRecord ?: return@launch
                try {
                    while (isActive && isSessionRunning()) {
                        // 按实时速率节流发送（50 帧/秒），避免积压突发导致对端 UDP 缓冲溢出丢包
                        val now = System.currentTimeMillis()
                        if (nextFrameAt > now) {
                            delay((nextFrameAt - now).milliseconds)
                        } else if (now - nextFrameAt > 200) {
                            // 发送落后过多：重置节奏，避免积压导致突发
                            nextFrameAt = now
                        }
                        nextFrameAt += frameIntervalMs

                        val read = record.read(buf, 0, buf.size)
                        if (read < 0) {
                            Logger.w(TAG, "屏幕音频捕获读取错误: $read")
                            break
                        }
                        try {
                            // AudioPlaybackCapture 在无音频源时 read 返回 0（正常静默），
                            // 补发静音帧维持 RTP 流连续，等待而非终止
                            val frame = if (read > 0) buf.copyOf(read) else silenceChunk
                            NativeCore.audioWriteFrame(frame)
                        } catch (_: Exception) {
                        }
                    }
                } finally {
                    try {
                        record.stop()
                    } catch (_: Exception) {
                    }
                    try {
                        record.release()
                    } catch (_: Exception) {
                    }
                    if (audioRecord === record) audioRecord = null
                }
            }
    }

    /** 停止采集：取出当前录音对象并停止，取消采集协程；不等待协程释放。 */
    fun stop() {
        val record = audioRecord
        audioRecord = null
        try {
            record?.stop()
        } catch (_: Exception) {
        }
        captureJob?.cancel()
        captureJob = null
    }
}
