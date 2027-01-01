package com.xzyht.notifyrelay.desktop.platform.media

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.data.AppPreferences
import com.xzyht.notifyrelay.data.prefString
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.media.MediaControlAction
import com.xzyht.notifyrelay.domain.feature.media.MediaControlPort
import com.xzyht.notifyrelay.domain.feature.media.MediaMessageReceiveMode
import com.xzyht.notifyrelay.domain.feature.media.MediaSessionSnapshot
import com.xzyht.notifyrelay.domain.feature.media.MiPlayAudioPortRegistry
import com.xzyht.notifyrelay.domain.feature.media.MiPlayReceiverMediaSession
import kotlinx.coroutines.flow.StateFlow

/**
 * 桌面端媒体控制端口。
 *
 * 实现 [MediaControlPort] 并装配本机会话轮询、会话表与状态上报：
 * - **本机会话轮询**：[DesktopLocalMediaSessionPoller] 经 `desktop/winbridge` 每秒取快照、
 *   推算进度并识别歌曲身份，结果写入 [DesktopMediaSessionStore]；
 * - **接收端会话**：MiPlay/AirPlay/DLNA 接收端活跃时投影为本机会话，覆盖轮询到的 SMTC 会话；
 * - **控制下发**：本机动作优先路由到接收端，否则经 [DesktopMediaKeySender] 注入系统媒体键，
 *   远端动作发 `DATA_MEDIA_CONTROL` 报文，由对端以本机媒体键执行；
 * - **状态上报**：[DesktopMediaStateReporter] 按「换曲」、固定周期与位置漂移经 Rust 合并引擎推送；
 * - **接收模式**：与 Android 同键（`media_message_receive_mode`），落公共 `Storage`。
 *
 * 会话表、轮询器与上报器对外直接暴露，调用方按设备查询、写入远端回推与启停轮询时使用真实协作者。
 */
class DesktopMediaControlPort(
    private val onlineDevices: () -> List<DeviceInfo>,
    /** 向指定设备发送一条 `DATA_MEDIA_CONTROL` 报文；返回是否已交给发送链路。 */
    private val sendControl: (DeviceInfo, String) -> Boolean = { _, _ -> false },
    /** 向指定设备推送本机媒体全量状态；`isEnd` 为真表示会话已结束。返回是否已入队。 */
    private val sendMediaState: (DeviceInfo, String, Boolean) -> Boolean = { _, _, _ -> false },
) : MediaControlPort {
    private companion object {
        const val TAG = "DesktopMedia"
        const val KEY_RECEIVE_MODE = "media_message_receive_mode"
    }

    /** 本机与远端会话表，也是对外会话流的数据源。 */
    internal val store = DesktopMediaSessionStore()

    /** 本机媒体状态上报器。 */
    internal val reporter = DesktopMediaStateReporter(onlineDevices, sendMediaState)

    /** 本机会话轮询器。 */
    internal val poller =
        DesktopLocalMediaSessionPoller(store, reporter) { snapshot, drifted ->
            onExternalLocalSession(snapshot, drifted)
        }

    @Volatile
    private var receiverActive = false

    @Volatile
    private var receiverSnapshot: MediaSessionSnapshot? = null

    @Volatile
    private var externalLocalSnapshot: MediaSessionSnapshot? = null

    @Volatile
    private var externalLocalDrifted = false

    override val sessionUpdates: StateFlow<MediaSessionSnapshot?> get() = store.sessionUpdates

    override fun currentSession(): MediaSessionSnapshot? = store.currentSession()

    override fun currentDevice(): DeviceInfo? = store.currentDevice()

    /** 指定设备的会话变化流。 */
    override fun sessionsFlow(): StateFlow<Map<String, MediaSessionSnapshot>> = store.sessionsFlow()

    override fun isEnabled(): Boolean = receiveMode() != MediaMessageReceiveMode.Off

    override fun receiveMode(): MediaMessageReceiveMode {
        val stored = AppPreferences.get(prefString(KEY_RECEIVE_MODE), MediaMessageReceiveMode.On.name)
        return runCatching { MediaMessageReceiveMode.valueOf(stored) }.getOrDefault(MediaMessageReceiveMode.On)
    }

    override fun setReceiveMode(mode: MediaMessageReceiveMode) {
        AppPreferences.set(prefString(KEY_RECEIVE_MODE), mode.name)
        if (!acceptsRemoteUnder(mode)) {
            // 不再接受远端媒体时立即撤下远端会话，避免界面残留已弃用的状态；本机会话不受影响
            store.dropRemoteSessions()
        }
    }

    /**
     * 该接收模式下是否接受远端媒体。
     *
     * 与 Android 侧同口径：仅音频模式要求本机正在接收音频。
     */
    private fun acceptsRemoteUnder(mode: MediaMessageReceiveMode): Boolean =
        when (mode) {
            MediaMessageReceiveMode.On -> true
            MediaMessageReceiveMode.Off -> false
            MediaMessageReceiveMode.AudioOnly ->
                MiPlayAudioPortRegistry.current
                    ?.snapshot()
                    ?.receiver
                    ?.playing == true
        }

    /** 刷新接收端会话并作为本机展示会话；接收端播放不向对端播报，轮询器读到的外部 SMTC 会话在其下方缓存。 */
    fun refreshReceiverSession(nowMs: Long = System.currentTimeMillis()) {
        val port = MiPlayAudioPortRegistry.current
        val state = port?.snapshot()
        val snapshot = state?.let { MiPlayReceiverMediaSession.toSnapshot(it, nowMs, receiverSnapshot) }
        val active = snapshot != null
        val wasActive = receiverActive
        receiverActive = active
        receiverSnapshot = snapshot
        if (active) {
            store.updateLocal(snapshot)
            return
        }
        if (wasActive) {
            // 接收端离开活跃：恢复外部本机会话（或保持无会话），上报状态由外部 SMTC 轮询独立维护
            store.updateLocal(externalLocalSnapshot)
        }
    }

    /** 轮询器读到外部 SMTC 会话后的回调；接收端活跃期间只缓存，不覆盖本机会话。 */
    private fun onExternalLocalSession(
        snapshot: MediaSessionSnapshot?,
        drifted: Boolean,
    ) {
        externalLocalSnapshot = snapshot
        externalLocalDrifted = drifted
        // 对端只接收外部 SMTC 会话；接收端播放不向对端播报。
        reporter.publishLocalState(snapshot, force = drifted)
        if (receiverActive) return
        store.updateLocal(snapshot)
    }

    /** 控制本机播放器：接收端活跃且可控制时路由到接收端，否则以系统媒体键下发。 */
    override fun localControl(action: MediaControlAction) {
        val port = MiPlayAudioPortRegistry.current
        val state = port?.snapshot()
        val receiverAction = state?.let { MiPlayReceiverMediaSession.toControlAction(it, action) }
        if (port != null && receiverAction != null) {
            port.control(receiverAction)
            port.refresh()
            return
        }
        val sent = DesktopMediaKeySender.send(action)
        if (!sent) Logger.w(TAG, "媒体键下发失败: " + action)
    }

    /**
     * 向远端设备发送控制指令。
     *
     * 动作名与 Android 侧 `handleMediaControl` 一致，由对端以本机媒体键执行；
     * 本机不再代为执行媒体键。
     */
    override fun sendToRemote(
        device: DeviceInfo,
        action: MediaControlAction,
    ): Boolean {
        if (onlineDevices().none { it.uuid == device.uuid }) return false
        val name =
            when (action) {
                MediaControlAction.PLAY_PAUSE -> "playPause"
                MediaControlAction.PREVIOUS -> "previous"
                MediaControlAction.NEXT -> "next"
            }
        val sent = sendControl(device, """{"type":"MEDIA_CONTROL","action":"$name"}""")
        if (!sent) Logger.w(TAG, "媒体指令下发失败: " + name + " 设备=" + device.displayName)
        return sent
    }
}
