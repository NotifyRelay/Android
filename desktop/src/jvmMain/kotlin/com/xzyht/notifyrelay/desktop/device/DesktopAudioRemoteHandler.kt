package com.xzyht.notifyrelay.desktop.device

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.desktop.DataLayerDesktop
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive

/**
 * 桌面端入站 scrcpy 音频控制处理。
 *
 * - `audioRequest`：对端请求本机把声音推到它那里播放；桌面端不支持，回执拒绝；
 * - `audioResponse`：对端对本机请求的回执；
 * - `audioStart` / `audioStop`：旧中继音频报文，当前仅保留 scrcpy 音频。
 */
internal object DesktopAudioRemoteHandler {
    private const val TAG = "DesktopAudio"

    /** 对端请求本机通过 scrcpy 推送音频。 */
    fun onAudioRequest(root: JsonObject) {
        Logger.w(TAG, "桌面端不支持通过 scrcpy 转发本机音频到对端")
        replyAudioResponse(root)
    }

    /** 对端对本机 audioRequest 的回执。 */
    fun onAudioResponse(root: JsonObject) {
        val accepted =
            (root["result"] as? JsonPrimitive)
                ?.content
                ?.equals("accepted", ignoreCase = true) ?: false
        if (!accepted) Logger.w(TAG, "对端拒绝了音频转发请求")
    }

    /** 旧中继音频启动报文；当前不再支持。 */
    fun onAudioStart(
        root: JsonObject,
        senderUuid: String? = null,
    ) {
        Logger.w(TAG, "收到不再支持的音频中继启动报文")
    }

    /** 旧中继音频停止报文；scrcpy 音频由本机停止按钮结束。 */
    fun onAudioStop() {
        Logger.d(TAG, "收到旧中继音频停止报文")
    }

    /** 回 audioResponse 给请求方。 */
    private fun replyAudioResponse(root: JsonObject) {
        val host = DataLayerDesktop.callbackHost() ?: return
        val fromUuid = (root["fromUuid"] as? JsonPrimitive)?.jsonPrimitive?.content.orEmpty()
        val device = DataLayerDesktop.findOnlineDevice(fromUuid) ?: return
        runCatching {
            host.sendDataMessage(
                device,
                "DATA_MEDIA_CONTROL",
                "{\"type\":\"MEDIA_CONTROL\",\"action\":\"audioResponse\",\"result\":\"rejected\"}",
            )
        }
    }
}
