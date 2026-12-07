package com.xzyht.notifyrelay.port.media

import android.content.Context
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.data.Storage
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.media.AudioOperationResult
import com.xzyht.notifyrelay.domain.feature.media.AudioRelayPort
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpyDefaults
import com.xzyht.notifyrelay.feature.device.service.DeviceConnectionManagerSingleton
import io.github.miuzarte.scrcpyforandroid.services.AudioForwardingService

/** 以现有设备端口与 scrcpy 服务实现 [AudioRelayPort]。 */
class AndroidAudioRelayPort(
    private val context: Context,
) : AudioRelayPort {
    override fun relayMode(): Int = Storage.getInt("audio_relay_mode", 0)

    override fun requestSendAudio(device: DeviceInfo): AudioOperationResult =
        try {
            if (relayMode() == 1) {
                DeviceConnectionManagerSingleton
                    .getAudioRelay(context)
                    .requestSendTo(device.ip, device.displayName, device.uuid)
                AudioOperationResult.Success("已请求" + device.displayName + "转发音频")
            } else {
                val deviceManager = DeviceConnectionManagerSingleton.getDeviceSend(context)
                if (deviceManager.requestAudioForwarding(device)) {
                    AudioOperationResult.Success("已请求" + device.displayName + "转发音频")
                } else {
                    AudioOperationResult.Failure("请求发送失败")
                }
            }
        } catch (e: Exception) {
            Logger.e("NotifyRelay", "请求音频转发异常", e)
            AudioOperationResult.Failure("请求发送异常: " + (e.message ?: ""))
        }

    override fun requestReceiveAudio(device: DeviceInfo): AudioOperationResult =
        try {
            if (relayMode() == 1) {
                DeviceConnectionManagerSingleton
                    .getAudioRelay(context)
                    .startReceive(device.uuid, 48000, 2)
                AudioOperationResult.Success("已启动中继音频接收")
            } else {
                val ok =
                    AudioForwardingService.startAudioForwarding(
                        context,
                        device.ip,
                        ScrcpyDefaults.ADB_PORT,
                        device.displayName,
                    )
                if (ok) {
                    AudioOperationResult.Success("正在连接" + device.displayName + "...")
                } else {
                    AudioOperationResult.Failure("启动失败，可能已有转发在进行中")
                }
            }
        } catch (e: Exception) {
            Logger.e("NotifyRelay", "播放对端音频异常", e)
            AudioOperationResult.Failure("启动异常: " + (e.message ?: ""))
        }

    override fun stopAudio() {
        AudioForwardingService
            .stopAudioForwarding(context)
        DeviceConnectionManagerSingleton.getAudioRelay(context).stop()
    }
}
