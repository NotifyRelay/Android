package com.xzyht.notifyrelay.feature.media.session

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.data.AppPreferences
import com.xzyht.notifyrelay.data.prefBoolean
import com.xzyht.notifyrelay.data.prefInt
import com.xzyht.notifyrelay.domain.feature.media.MediaMessageReceiveMode
import com.xzyht.notifyrelay.domain.feature.media.MiPlayAudioPortRegistry
import io.github.miuzarte.scrcpyforandroid.services.AudioForwardingService

/**
 * 远端媒体超级岛的接收模式与入站准入判定。
 *
 * 模式以整数持久化在 [AppPreferences]：`0`=开启，`1`=关闭，`2`=仅音频中继运行时接收；
 * 旧版本只有布尔键 `remote_media_island_enabled`，整数键缺失时按该布尔值回退。
 */
internal object RemoteMediaReceivePolicy {
    private const val TAG = "RemoteMediaSessionManager"
    private const val KEY_ENABLED = "remote_media_island_enabled"
    private const val DEFAULT_ENABLED = true
    private const val KEY_RECEIVE_MODE = "remote_media_message_receive_mode"
    private const val MODE_ON = 0
    private const val MODE_OFF = 1
    private const val MODE_AUDIO_ONLY = 2

    fun isEnabled(): Boolean = getReceiveMode() != MediaMessageReceiveMode.Off

    /** 等价于在开启与关闭之间切换接收模式。 */
    fun setEnabled(enabled: Boolean) {
        setReceiveMode(if (enabled) MediaMessageReceiveMode.On else MediaMessageReceiveMode.Off)
    }

    fun getReceiveMode(): MediaMessageReceiveMode {
        val stored =
            try {
                AppPreferences.get(prefInt(KEY_RECEIVE_MODE), -1)
            } catch (_: Exception) {
                -1
            }

        if (stored == -1) {
            val enabled =
                try {
                    AppPreferences.get(prefBoolean(KEY_ENABLED), DEFAULT_ENABLED)
                } catch (_: Exception) {
                    DEFAULT_ENABLED
                }
            return if (enabled) MediaMessageReceiveMode.On else MediaMessageReceiveMode.Off
        }

        return when (stored) {
            MODE_OFF -> MediaMessageReceiveMode.Off
            MODE_AUDIO_ONLY -> MediaMessageReceiveMode.AudioOnly
            else -> MediaMessageReceiveMode.On
        }
    }

    /**
     * 写入接收模式；存储异常只记日志。切换为关闭时清除当前会话。
     */
    fun setReceiveMode(mode: MediaMessageReceiveMode) {
        try {
            val value =
                when (mode) {
                    MediaMessageReceiveMode.On -> MODE_ON
                    MediaMessageReceiveMode.Off -> MODE_OFF
                    MediaMessageReceiveMode.AudioOnly -> MODE_AUDIO_ONLY
                }
            AppPreferences.set(prefInt(KEY_RECEIVE_MODE), value)
            AppPreferences.set(prefBoolean(KEY_ENABLED), mode != MediaMessageReceiveMode.Off)
            if (mode == MediaMessageReceiveMode.Off) {
                RemoteMediaSessionStore.clearSession()
            }
            Logger.i(TAG, "远端媒体超级岛接收模式已设置为: $mode")
        } catch (e: Exception) {
            Logger.e(TAG, "设置远端媒体超级岛接收模式失败", e)
        }
    }

    /** 当前模式是否接收媒体报文；仅音频模式要求 scrcpy 音频转发正在运行。 */
    fun shouldReceiveMediaMessage(): Boolean =
        when (getReceiveMode()) {
            MediaMessageReceiveMode.On -> true
            MediaMessageReceiveMode.Off -> false
            MediaMessageReceiveMode.AudioOnly ->
                AudioForwardingService.isAudioForwardingRunning() ||
                    MiPlayAudioPortRegistry.current
                        ?.snapshot()
                        ?.receiver
                        ?.playing == true
        }
}
