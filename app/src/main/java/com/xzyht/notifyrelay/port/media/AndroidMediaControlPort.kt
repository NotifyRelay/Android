package com.xzyht.notifyrelay.port.media

import android.content.Context
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.media.LOCAL_SESSION_KEY
import com.xzyht.notifyrelay.domain.feature.media.MediaControlAction
import com.xzyht.notifyrelay.domain.feature.media.MediaControlPort
import com.xzyht.notifyrelay.domain.feature.media.MediaMessageReceiveMode
import com.xzyht.notifyrelay.domain.feature.media.MediaSessionSnapshot
import com.xzyht.notifyrelay.domain.feature.media.MiPlayAudioPortRegistry
import com.xzyht.notifyrelay.domain.feature.media.MiPlayReceiverMediaSession
import com.xzyht.notifyrelay.feature.device.service.DeviceConnectionManagerSingleton
import com.xzyht.notifyrelay.feature.media.sample.toSnapshot
import com.xzyht.notifyrelay.feature.media.session.AndroidReceiverMediaSessionBridge
import com.xzyht.notifyrelay.feature.media.session.MediaControlUtil
import com.xzyht.notifyrelay.feature.media.session.RemoteMediaControlSender
import com.xzyht.notifyrelay.feature.media.session.RemoteMediaReceivePolicy
import com.xzyht.notifyrelay.feature.media.session.RemoteMediaSessionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** 以 [RemoteMediaSessionStore]、接收端会话桥、[RemoteMediaReceivePolicy]、[RemoteMediaControlSender] 与 [MediaControlUtil] 实现 [MediaControlPort]。 */
class AndroidMediaControlPort(
    private val context: Context,
) : MediaControlPort {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _sessionUpdates = MutableStateFlow<MediaSessionSnapshot?>(null)
    override val sessionUpdates: StateFlow<MediaSessionSnapshot?> = _sessionUpdates.asStateFlow()
    private val _sessions = MutableStateFlow<Map<String, MediaSessionSnapshot>>(emptyMap())

    init {
        scope.launch {
            combine(RemoteMediaSessionStore.sessions, AndroidReceiverMediaSessionBridge.session) { remote, receiver ->
                if (receiver != null) remote + (LOCAL_SESSION_KEY to receiver) else remote
            }.collect { sessions ->
                _sessions.value = sessions
            }
        }
    }

    override fun currentSession(): MediaSessionSnapshot? = AndroidReceiverMediaSessionBridge.session.value ?: RemoteMediaSessionStore.getCurrentSession()?.toSnapshot()

    override fun currentDevice(): DeviceInfo? = if (AndroidReceiverMediaSessionBridge.session.value != null) null else RemoteMediaSessionStore.getCurrentDevice()

    override fun isEnabled(): Boolean = RemoteMediaReceivePolicy.isEnabled()

    override fun receiveMode(): MediaMessageReceiveMode = RemoteMediaReceivePolicy.getReceiveMode()

    override fun setReceiveMode(mode: MediaMessageReceiveMode) {
        RemoteMediaReceivePolicy.setReceiveMode(mode)
    }

    override fun localControl(action: MediaControlAction) {
        val port = MiPlayAudioPortRegistry.current
        val receiverAction =
            port?.snapshot()?.let { state -> MiPlayReceiverMediaSession.toControlAction(state, action) }
        if (port != null && receiverAction != null) {
            port.control(receiverAction)
            port.refresh()
            return
        }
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

    /** 分设备会话映射：远端回推与接收端本机会话合并。 */
    override fun sessionsFlow(): StateFlow<Map<String, MediaSessionSnapshot>> = _sessions
}
