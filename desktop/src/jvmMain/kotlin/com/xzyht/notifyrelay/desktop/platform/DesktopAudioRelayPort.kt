package com.xzyht.notifyrelay.desktop.platform

import com.xzyht.notifyrelay.desktop.platform.scrcpy.DesktopScrcpyLauncher
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.media.AudioOperationResult
import com.xzyht.notifyrelay.domain.feature.media.AudioRelayPort
import java.util.concurrent.ConcurrentHashMap

/**
 * 桌面端 scrcpy 音频端口。
 *
 * 两个方向语义不同：
 * - [requestSendAudio]：请求对端通过 scrcpy 转发本机音频；
 * - [requestReceiveAudio]：本机启动仅音频 scrcpy 拉取对端声音。
 */
class DesktopAudioRelayPort(
    /** 发送一条 `DATA_MEDIA_CONTROL` 报文；返回是否已交给发送链路。 */
    private val sendControl: (DeviceInfo, String) -> Boolean = { _, _ -> false },
) : AudioRelayPort {
    override fun relayMode(): Int = 0

    /** 请求对端通过 scrcpy 把本机音频转发到对端。 */
    override fun requestSendAudio(device: DeviceInfo): AudioOperationResult {
        val sent =
            sendControl(
                device,
                "{\"type\":\"MEDIA_CONTROL\",\"action\":\"$ACTION_AUDIO_REQUEST\"}",
            )
        return if (sent) {
            AudioOperationResult.Success("已请求" + device.displayName + "转发音频")
        } else {
            AudioOperationResult.Failure("请求发送失败，请确认设备在线")
        }
    }

    /** 本机启动仅音频 scrcpy 拉取对端声音。 */
    override fun requestReceiveAudio(device: DeviceInfo): AudioOperationResult {
        val ok =
            DesktopScrcpyLauncher.launchAudio(
                deviceUuid = device.uuid,
                deviceName = device.displayName,
                deviceIp = device.ip,
            )
        if (!ok) return AudioOperationResult.Failure("启动失败，可能已有音频转发在进行中")
        activeDevices[device.uuid] = device
        return AudioOperationResult.Success("正在连接" + device.displayName + "...")
    }

    override fun stopAudio() {
        activeDevices.values.forEach { device ->
            DesktopScrcpyLauncher.stopByDeviceUuid(device.uuid, device.displayName, device.ip)
        }
        activeDevices.clear()
    }

    /** 正在经 scrcpy 拉流音频的设备：UUID → 设备信息。 */
    private val activeDevices = ConcurrentHashMap<String, DeviceInfo>()

    private companion object {
        const val ACTION_AUDIO_REQUEST = "audioRequest"
    }
}
