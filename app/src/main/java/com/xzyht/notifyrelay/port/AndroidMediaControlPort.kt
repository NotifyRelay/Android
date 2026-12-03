package com.xzyht.notifyrelay.port

import android.content.Context
import com.xzyht.notifyrelay.feature.device.service.DeviceConnectionManagerSingleton
import com.xzyht.notifyrelay.feature.media.MediaControlUtil
import com.xzyht.notifyrelay.feature.media.RemoteMediaSessionManager
import com.xzyht.notifyrelay.feature.media.toSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import notifyrelay.domain.feature.device.model.DeviceInfo
import notifyrelay.domain.feature.media.MediaControlAction
import notifyrelay.domain.feature.media.MediaControlPort
import notifyrelay.domain.feature.media.MediaMessageReceiveMode
import notifyrelay.domain.feature.media.MediaSessionSnapshot

/** 以 [com.xzyht.notifyrelay.feature.media.RemoteMediaSessionManager] 与 [com.xzyht.notifyrelay.feature.media.MediaControlUtil] 实现 [MediaControlPort]。 */
class AndroidMediaControlPort(
    private val context: Context,
) : MediaControlPort {
    private val _sessionUpdates = MutableStateFlow<MediaSessionSnapshot?>(null)
    override val sessionUpdates: StateFlow<MediaSessionSnapshot?> = _sessionUpdates.asStateFlow()

    override fun currentSession(): MediaSessionSnapshot? = RemoteMediaSessionManager.getCurrentSession()?.toSnapshot()

    override fun currentDevice(): DeviceInfo? = RemoteMediaSessionManager.getCurrentDevice()

    override fun isEnabled(): Boolean = RemoteMediaSessionManager.isEnabled()

    override fun receiveMode(): MediaMessageReceiveMode = RemoteMediaSessionManager.getReceiveMode()

    override fun setReceiveMode(mode: MediaMessageReceiveMode) {
        RemoteMediaSessionManager.setReceiveMode(mode)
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
        when (action) {
            MediaControlAction.PLAY_PAUSE -> RemoteMediaSessionManager.onPlayPause(deviceManager)
            MediaControlAction.PREVIOUS -> RemoteMediaSessionManager.onPrevious(deviceManager)
            MediaControlAction.NEXT -> RemoteMediaSessionManager.onNext(deviceManager)
        }
        return true
    }

    /**
     * 分设备会话映射。
     *
     * 直接暴露 [RemoteMediaSessionManager.sessions]：会话状态由该管理器持有并发布，
     * 端口不另造流，避免每次取用都产生新的订阅源。
     */
    override fun sessionsFlow(): StateFlow<Map<String, MediaSessionSnapshot>> = RemoteMediaSessionManager.sessions
}
