package com.xzyht.notifyrelay.desktop.platform.media

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.desktop.platform.WinBridgeNative
import com.xzyht.notifyrelay.domain.feature.media.MediaControlAction
import com.xzyht.notifyrelay.winbridge.ffi.MediaKey

/**
 * 媒体键注入。
 *
 * 数据来自子模块 `desktop/winbridge`：原生侧优先对当前持有的媒体会话调用其控制接口，
 * 会话不存在或不支持该动作时回退为注入系统媒体键（`keybd_event`），
 * 由当前持有媒体会话的应用响应。
 *
 * 非 Windows 或注入失败时返回 false，调用方只记录日志。
 */
internal object DesktopMediaKeySender {
    private const val TAG = "DesktopMediaKey"

    /** 按媒体控制动作注入本机媒体键；返回是否已注入。 */
    fun send(action: MediaControlAction): Boolean =
        when (action) {
            MediaControlAction.PLAY_PAUSE -> playPause()
            MediaControlAction.PREVIOUS -> previous()
            MediaControlAction.NEXT -> next()
        }

    /** 播放/暂停。 */
    fun playPause(): Boolean = send(MediaKey.PLAY_PAUSE)

    /** 上一首。 */
    fun previous(): Boolean = send(MediaKey.PREVIOUS)

    /** 下一首。 */
    fun next(): Boolean = send(MediaKey.NEXT)

    /** 下发一条媒体控制指令。 */
    private fun send(action: MediaKey): Boolean {
        val sent = WinBridgeNative.sendMediaControl(action)
        if (!sent) Logger.w(TAG, "媒体键下发失败: " + action)
        return sent
    }
}
