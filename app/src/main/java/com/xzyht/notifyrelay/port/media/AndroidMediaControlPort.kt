package com.xzyht.notifyrelay.port.media

import android.content.Context
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.media.MediaControlAction
import com.xzyht.notifyrelay.domain.feature.media.MediaControlPort
import com.xzyht.notifyrelay.domain.feature.media.MediaMessageReceiveMode
import com.xzyht.notifyrelay.domain.feature.media.MediaSessionSnapshot
import com.xzyht.notifyrelay.feature.device.service.DeviceConnectionManagerSingleton
import com.xzyht.notifyrelay.feature.media.sample.toSnapshot
import com.xzyht.notifyrelay.feature.media.session.MediaControlUtil
import com.xzyht.notifyrelay.feature.media.session.RemoteMediaControlSender
import com.xzyht.notifyrelay.feature.media.session.RemoteMediaReceivePolicy
import com.xzyht.notifyrelay.feature.media.session.RemoteMediaSessionStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 以 [RemoteMediaSessionStore]、[RemoteMediaReceivePolicy]、[RemoteMediaControlSender] 与 [MediaControlUtil] 实现 [MediaControlPort]。 */
class AndroidMediaControlPort(
    private val context: Context,
) : MediaControlPort {
    private val _sessionUpdates = MutableStateFlow<MediaSessionSnapshot?>(null)
    override val sessionUpdates: StateFlow<MediaSessionSnapshot?> = _sessionUpdates.asStateFlow()

    override fun currentSession(): MediaSessionSnapshot? = RemoteMediaSessionStore.getCurrentSession()?.toSnapshot()

    override fun currentDevice(): DeviceInfo? = RemoteMediaSessionStore.getCurrentDevice()

    override fun isEnabled(): Boolean = RemoteMediaReceivePolicy.isEnabled()

    override fun receiveMode(): MediaMessageReceiveMode = RemoteMediaReceivePolicy.getReceiveMode()

    override fun setReceiveMode(mode: MediaMessageReceiveMode) {
        RemoteMediaReceivePolicy.setReceiveMode(mode)
    }

    override fun localControl(action: MediaControlAction) {
        when (action) {
            MediaControlAction.PLAY_PAUSE -> MediaControlUtil.playPause()
            MediaControlAction.PREVIOUS -> MediaControlUtil.previous()
            MediaControlAction.NEXT -> MediaControlUtil.next()
        }
    }

    override fun sendToRemote(
        device: DeviceInfo,
        action: MediaControlAction,
    ): Boolean {
        val deviceManager =
            DeviceConnectionManagerSingleton
                .getDeviceMessage(context)
        val currentDevice = RemoteMediaSessionStore.getCurrentDevice()
        when (action) {
            MediaControlAction.PLAY_PAUSE -> RemoteMediaControlSender.playPause(deviceManager, currentDevice)
            MediaControlAction.PREVIOUS -> RemoteMediaControlSender.previous(deviceManager, currentDevice)
            MediaControlAction.NEXT -> RemoteMediaControlSender.next(deviceManager, currentDevice)
        }
        return true
    }

    /**
     * 分设备会话映射。
     *
     * 直接暴露 [RemoteMediaSessionStore.sessions]：会话状态由该 Store 持有并发布，
     * 端口不另造流，避免每次取用都产生新的订阅源。
     */
    override fun sessionsFlow(): StateFlow<Map<String, MediaSessionSnapshot>> = RemoteMediaSessionStore.sessions
}
