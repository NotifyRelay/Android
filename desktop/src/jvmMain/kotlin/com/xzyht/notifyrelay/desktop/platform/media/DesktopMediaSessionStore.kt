package com.xzyht.notifyrelay.desktop.platform.media

import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.media.MediaSessionSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * 桌面端媒体会话表。
 *
 * 按设备分别保存会话：本机固定占用 `local` 键，远端设备按 UUID 保存，互不覆盖。
 * 对外「当前会话」优先反映本机，本机无会话时保留最近一次远端回推。
 */
internal class DesktopMediaSessionStore {
    private companion object {
        /** 本机会话在分设备表里的键。 */
        const val LOCAL_KEY = "local"
    }

    /**
     * 各设备各自的会话。
     *
     * 键为设备 UUID；本机会话固定用 [LOCAL_KEY]。分设备保存，
     * 避免多台设备（含本机）的媒体状态互相覆盖。
     */
    private val sessionsByDevice = MutableStateFlow<Map<String, MediaSessionSnapshot>>(emptyMap())

    /** 对外仍暴露「当前会话」：优先本机，其次最近更新的远端。 */
    private val sessionState = MutableStateFlow<MediaSessionSnapshot?>(null)

    /** 当前会话变化流。 */
    val sessionUpdates: StateFlow<MediaSessionSnapshot?> = sessionState.asStateFlow()

    /** 当前会话所属设备（本机会话为 null）。 */
    @Volatile
    private var currentDeviceState: DeviceInfo? = null

    /** 当前会话。 */
    fun currentSession(): MediaSessionSnapshot? = sessionState.value

    /** 当前会话所属设备；本机会话为 null。 */
    fun currentDevice(): DeviceInfo? = currentDeviceState

    /** 取指定设备的会话；[deviceUuid] 为空表示本机。 */
    fun sessionOf(deviceUuid: String?): MediaSessionSnapshot? = sessionsByDevice.value[deviceUuid ?: LOCAL_KEY]

    /** 指定设备的会话变化流。 */
    fun sessionsFlow(): StateFlow<Map<String, MediaSessionSnapshot>> = sessionsByDevice.asStateFlow()

    /**
     * 写入本机会话并刷新当前会话。
     *
     * [snapshot] 为空表示本机已无会话：当前会话所属设备是本机或为空时清空对外当前会话，
     * 最近一次远端回推保持不变。
     */
    fun updateLocal(snapshot: MediaSessionSnapshot?) {
        // 本机会话单独占一个键，不与远端设备的会话互相覆盖
        sessionsByDevice.update { current ->
            if (snapshot == null) current - LOCAL_KEY else current + (LOCAL_KEY to snapshot)
        }
        // 对外「当前会话」以本机为准（本机无会话时保留最近一次远端回推）
        if (snapshot != null) {
            currentDeviceState = null
            sessionState.value = snapshot
        } else if (currentDeviceState == null) {
            sessionState.value = null
        }
    }

    /** 更新远端回推的会话；[snapshot] 为空表示该设备会话结束。 */
    fun updateRemote(
        device: DeviceInfo?,
        snapshot: MediaSessionSnapshot?,
    ) {
        val key = device?.uuid ?: LOCAL_KEY
        sessionsByDevice.update { current ->
            if (snapshot == null) current - key else current + (key to snapshot)
        }
        // 对外「当前会话」：优先反映最近一次远端回推（页面按设备取用时走 sessionOf）
        currentDeviceState = device
        sessionState.value = snapshot
    }

    /** 撤下全部远端会话，保留本机会话。 */
    fun dropRemoteSessions() {
        sessionsByDevice.update { current -> current.filterKeys { it == LOCAL_KEY } }
        currentDeviceState = null
        sessionState.value = sessionsByDevice.value[LOCAL_KEY]
    }
}
