package com.xzyht.notifyrelay.feature.media.session

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.core.device.*
import com.xzyht.notifyrelay.domain.feature.device.model.*
import com.xzyht.notifyrelay.domain.feature.device.service.contract.*
import org.json.JSONObject

/**
 * 本机对当前远端媒体会话发送控制指令。
 *
 * 指令以 `DATA_MEDIA_CONTROL` 加密报文发往当前会话所属设备；无当前会话时不发送，
 * 发送异常只记日志。
 */
internal object RemoteMediaControlSender {
    private const val TAG = "RemoteMediaSessionManager"

    fun playPause(
        deviceManager: DeviceAuthTablePort,
        device: DeviceInfo?,
    ) {
        send(deviceManager, device, "playPause")
    }

    fun previous(
        deviceManager: DeviceAuthTablePort,
        device: DeviceInfo?,
    ) {
        send(deviceManager, device, "previous")
    }

    fun next(
        deviceManager: DeviceAuthTablePort,
        device: DeviceInfo?,
    ) {
        send(deviceManager, device, "next")
    }

    fun send(
        deviceManager: DeviceAuthTablePort,
        device: DeviceInfo?,
        action: String,
    ) {
        if (device == null) return

        try {
            val raw =
                JSONObject()
                    .apply {
                        put("type", "MEDIA_CONTROL")
                        put("action", action)
                    }.toString()
            ProtocolSender.sendEncrypted(deviceManager, device, "DATA_MEDIA_CONTROL", raw)
            Logger.i(TAG, "已发送媒体控制指令: $action 到 ${device.displayName}")
        } catch (e: Exception) {
            Logger.e(TAG, "发送媒体控制指令失败", e)
        }
    }
}
