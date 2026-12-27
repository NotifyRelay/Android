package com.xzyht.notifyrelay.feature.device.service

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.xzyht.notifyrelay.base.util.ToastUtils
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpyDefaults
import io.github.miuzarte.scrcpyforandroid.services.AudioForwardingService

/**
 * scrcpy 音频转发的入站控制处理。
 *
 * 与设备连接解耦：只依赖「按 uuid 反查设备」与「发送一条 DATA_MEDIA_CONTROL 报文」两个能力。
 */
class AudioRelayController(
    private val context: Context,
    /** 按 uuid 反查设备信息（用于发送控制报文与展示名称）。 */
    private val resolveDeviceInfo: (uuid: String) -> DeviceInfo?,
    /** 发送一条 DATA_MEDIA_CONTROL 明文报文。 */
    private val sendMediaControl: (target: DeviceInfo, plaintext: String) -> Unit,
) {
    companion object {
        private const val ACTION_AUDIO_RESPONSE = "audioResponse"
    }

    /** 远端请求本机通过 scrcpy 转发音频：启动仅音频转发并回执结果。 */
    fun handleAudioRequest(remoteUuid: String) {
        val device = resolveDeviceInfo(remoteUuid) ?: return
        val ok =
            AudioForwardingService.startAudioForwarding(
                context,
                device.ip,
                ScrcpyDefaults.ADB_PORT,
                device.displayName,
            )
        val result = if (ok) "accepted" else "rejected"
        sendMediaControl(device, "{\"type\":\"MEDIA_CONTROL\",\"action\":\"$ACTION_AUDIO_RESPONSE\",\"result\":\"$result\"}")
    }

    /** 远端对 `audioRequest` 的回执（`audioResponse`）。 */
    fun handleAudioResponse(accepted: Boolean) {
        if (accepted) return
        // 由 Rust 回调线程触发，Toast 必须在主线程 Looper 上执行
        Handler(Looper.getMainLooper()).post {
            ToastUtils.showShortToast(context, "音频转发请求被拒绝")
        }
    }

    /** 远端停止音频转发。 */
    fun handleAudioStop() {
        AudioForwardingService.stopAudioForwarding(context)
    }
}
