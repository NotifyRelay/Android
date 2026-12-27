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
import com.xzyht.notifyrelay.core.ffi.MiPlayPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * Android 屏幕音频采集。
 *
 * 采集结果按 20ms 节奏送入 core；未进入 Streaming 阶段的帧不送入。
 */
internal class MiPlayCapture(
    private val context: Context,
) {
    private companion object {
        const val TAG = "MiPlayCapture"
    }

    private var audioRecord: AudioRecord? = null
    private var captureJob: Job? = null

    /** 采集是否仍在运行。 */
    fun isActive(): Boolean = captureJob?.isActive == true || audioRecord != null

    /** 启动屏幕音频采集；失败时已经提示或记录原因。 */
    fun start(
        mediaProjection: MediaProjection,
        sampleRate: Int = 48000,
        channels: Int = 2,
    ): Boolean {
        if (isActive()) return true
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Logger.w(TAG, "缺少 RECORD_AUDIO 权限，无法启动屏幕音频采集")
            ToastUtils.showShortToast(context, "缺少录音权限，无法捕获屏幕声音")
            return false
        }
        val channelConfig = if (channels == 2) AudioFormat.CHANNEL_IN_STEREO else AudioFormat.CHANNEL_IN_MONO
        val minBuffer = AudioRecord.getMinBufferSize(sampleRate, channelConfig, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuffer <= 0) {
            Logger.w(TAG, "屏幕音频采集参数不可用: rate=$sampleRate channels=$channels")
            return false
        }
        val bufferSize = (minBuffer * 2).coerceAtLeast(8192)
        val record =
            try {
                val config =
                    AudioPlaybackCaptureConfiguration
                        .Builder(mediaProjection)
                        .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                        .addMatchingUsage(AudioAttributes.USAGE_GAME)
                        .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                        .build()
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
            } catch (error: Exception) {
                Logger.e(TAG, "创建屏幕音频采集器异常", error)
                return false
            }
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            Logger.w(TAG, "屏幕音频采集器初始化失败: state=${record.state}")
            return false
        }
        audioRecord = record
        try {
            record.startRecording()
        } catch (error: Exception) {
            Logger.w(TAG, "启动屏幕音频采集失败: ${error.message}", error)
            audioRecord = null
            record.release()
            return false
        }
        val bytesPerFrame = sampleRate * channels * 2 * 20 / 1000
        val buf = ByteArray(bytesPerFrame)
        val frameIntervalMs = 20L
        captureJob =
            CoroutineScope(Dispatchers.IO).launch {
                var nextFrameAt = 0L
                var loggedPushFailure = false
                try {
                    while (isActive) {
                        val phase = NativeCore.miplaySnapshot()?.phase
                        if (phase != MiPlayPhase.CONNECTING && phase != MiPlayPhase.STREAMING) {
                            break
                        }
                        val now = System.currentTimeMillis()
                        if (nextFrameAt > now) {
                            delay((nextFrameAt - now).milliseconds)
                        } else if (now - nextFrameAt > 200) {
                            nextFrameAt = now
                        }
                        nextFrameAt += frameIntervalMs
                        val read = record.read(buf, 0, buf.size)
                        if (read < 0) {
                            Logger.w(TAG, "屏幕音频采集读取错误: read=$read phase=$phase")
                            break
                        }
                        if (read > 0 && NativeCore.miplaySnapshot()?.phase == MiPlayPhase.STREAMING) {
                            val failure = NativeCore.miplaySendPushPcm(sampleRate, channels, buf.copyOf(read))
                            if (failure != null && !loggedPushFailure) {
                                loggedPushFailure = true
                                Logger.w(TAG, "PCM 写入失败: code=${failure.code} message=${failure.message}")
                            }
                        }
                    }
                } catch (error: Exception) {
                    Logger.e(TAG, "采集循环异常", error)
                } finally {
                    runCatching { record.stop() }
                    runCatching { record.release() }
                    if (audioRecord === record) audioRecord = null
                }
            }
        return true
    }

    /** 停止采集并取消读取协程。 */
    fun stop() {
        val record = audioRecord
        audioRecord = null
        runCatching { record?.stop() }
        captureJob?.cancel()
        captureJob = null
    }
}
