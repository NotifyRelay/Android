package com.xzyht.notifyrelay.port.notification

import android.content.Context
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.core.device.appsync.IconSyncManagerCore
import com.xzyht.notifyrelay.core.device.service.callback.DataMessagePort
import com.xzyht.notifyrelay.core.device.service.callback.DeviceCallbackHost
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.media.MediaControlAction
import com.xzyht.notifyrelay.domain.feature.media.MiPlayAudioPortRegistry
import com.xzyht.notifyrelay.domain.feature.media.MiPlayReceiverMediaSession
import com.xzyht.notifyrelay.feature.appslist.AppLaunchManager
import com.xzyht.notifyrelay.feature.appslist.sync.AppListSyncManager
import com.xzyht.notifyrelay.feature.clipboard.ClipboardProcessor
import com.xzyht.notifyrelay.feature.device.service.AudioRelayController
import com.xzyht.notifyrelay.feature.device.service.DeviceConnectionManager
import com.xzyht.notifyrelay.feature.media.session.MediaControlUtil
import com.xzyht.notifyrelay.feature.media.session.RemoteMediaSessionStore
import com.xzyht.notifyrelay.feature.sync.NotificationProcessor
import com.xzyht.notifyrelay.feature.sync.StatusProcessor
import com.xzyht.notifyrelay.feature.sync.SuperIslandProcessor
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Android 侧入站数据报文的业务实现。
 *
 * 报文分发由公共端 [com.xzyht.notifyrelay.core.device.service.callback.DataCallbackHandler] 完成，
 * 本类只承载各业务处理器的调用。
 *
 * 约束：
 * - 回调运行在 JNA 附加线程，耗时/阻塞操作必须投递到 [DeviceCallbackHost.callbackScope]；
 * - 回调内禁止同步调用 `NativeCore.getDeviceList()`（core 重入崩溃）。
 */
class AndroidDataMessagePort(
    private val host: DeviceCallbackHost,
    private val context: Context,
    private val audioRelay: AudioRelayController,
    private val deviceManager: DeviceConnectionManager,
) : DataMessagePort {
    companion object {
        private const val TAG = "CoreCb"
    }

    override fun onNotification(
        deviceUuid: String,
        payload: String,
    ) {
        NotificationProcessor.process(
            context,
            deviceManager,
            host.callbackScope,
            NotificationProcessor.NotificationInput("DATA_NOTIFICATION", payload, deviceUuid),
            host.notificationDataReceivedCallbacks,
        )
    }

    override fun onMediaPlay(
        device: DeviceInfo,
        payload: String,
    ) {
        RemoteMediaSessionStore.onMediaMessageReceived(context, JSONObject(payload), device)
    }

    override fun onIconRequest(
        device: DeviceInfo,
        payload: String,
    ) {
        IconSyncManagerCore.onInboundIconRequest(payload, deviceManager, device)
    }

    override fun onIconResponse(payload: String) {
        IconSyncManagerCore.onInboundIconResponse(payload)
    }

    override fun onAppListRequest(
        device: DeviceInfo,
        payload: String,
    ) {
        AppListSyncManager.handleAppListRequest(payload, deviceManager, device, context)
    }

    override fun onAppListResponse(
        deviceUuid: String,
        payload: String,
    ) {
        AppListSyncManager.handleAppListResponse(payload, deviceUuid, deviceManager)
    }

    override fun onMediaControl(
        deviceUuid: String,
        payload: String,
    ) = handleMediaControl(deviceUuid, payload)

    override fun onClipboard(payload: String) {
        ClipboardProcessor.process(context, ClipboardProcessor.ClipboardInput("DATA_CLIPBOARD", payload, ""))
    }

    override fun onStatus(
        deviceUuid: String,
        payload: String,
    ) {
        StatusProcessor.process(
            context,
            StatusProcessor.StatusInput("DATA_STATUS", payload, deviceUuid),
            host.notificationDataReceivedCallbacks,
        )
    }

    override fun onAppLaunch(
        device: DeviceInfo,
        payload: String,
    ) {
        AppLaunchManager.handleAppLaunchRequest(payload, context)
    }

    override fun onSuperIsland(
        deviceUuid: String,
        payload: String,
    ) {
        SuperIslandProcessor.process(context, payload, deviceUuid)
    }

    /** 媒体控制：播放控制直达本机媒体，音频转发动作交由音频控制器。 */
    private fun handleMediaControl(
        uuid: String,
        text: String,
    ) {
        val json = JSONObject(text)
        when (val action = json.getString("action")) {
            "playPause" ->
                runLocalMediaAction(uuid, action) {
                    if (!controlReceiver(MediaControlAction.PLAY_PAUSE)) MediaControlUtil.playPause()
                }
            "next" ->
                runLocalMediaAction(uuid, action) {
                    if (!controlReceiver(MediaControlAction.NEXT)) MediaControlUtil.next()
                }
            "previous" ->
                runLocalMediaAction(uuid, action) {
                    if (!controlReceiver(MediaControlAction.PREVIOUS)) MediaControlUtil.previous()
                }
            "audioRequest" -> host.callbackScope.launch { audioRelay.handleAudioRequest(uuid) }
            "audioResponse" ->
                audioRelay.handleAudioResponse(json.optString("result", "rejected") == "accepted")
            "audioStop" ->
                host.callbackScope.launch {
                    audioRelay.handleAudioStop()
                }
        }
    }

    /** 接收端活跃且可控制时把远端媒体指令路由到接收端；返回是否已消费。 */
    private fun controlReceiver(action: MediaControlAction): Boolean {
        val port = MiPlayAudioPortRegistry.current ?: return false
        val receiverAction = MiPlayReceiverMediaSession.toControlAction(port.snapshot(), action) ?: return false
        port.control(receiverAction)
        port.refresh()
        return true
    }

    /** 执行本机媒体控制并回执结果（失败原因随回执一并返回远端）。 */
    private fun runLocalMediaAction(
        uuid: String,
        action: String,
        block: () -> Unit,
    ) {
        try {
            block()
            sendMediaControlResponse(uuid, action, "success", null)
        } catch (e: Exception) {
            sendMediaControlResponse(uuid, action, "error", e.message)
        }
    }

    /** 媒体控制响应：以 DATA_STATUS 承载，originalHeader 标明真实来源。 */
    private fun sendMediaControlResponse(
        remoteUuid: String,
        action: String,
        result: String,
        errorMessage: String?,
    ) {
        try {
            val raw =
                JSONObject()
                    .apply {
                        put("originalHeader", "DATA_MEDIA_CONTROL")
                        put("action", action)
                        put("result", result)
                        if (errorMessage != null) put("errorMessage", errorMessage)
                    }.toString()
            host.resolveDevice(remoteUuid)?.let { replyToDevice(it, raw) }
        } catch (e: Exception) {
            Logger.e(TAG, "sendMediaControlResponse", e)
        }
    }

    private fun replyToDevice(
        target: DeviceInfo,
        raw: String,
    ) {
        host.sendDataMessage(target, "DATA_STATUS", raw)
    }
}
