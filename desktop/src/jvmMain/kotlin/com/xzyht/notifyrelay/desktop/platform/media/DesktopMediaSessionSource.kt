package com.xzyht.notifyrelay.desktop.platform.media

import com.xzyht.notifyrelay.desktop.platform.WinBridgeNative
import com.xzyht.notifyrelay.winbridge.ffi.PlaybackStatus
import java.util.Base64

/**
 * 本机系统媒体会话（SMTC）读取。
 *
 * 数据来自子模块 `desktop/winbridge`：它直读 Windows 的
 * `GlobalSystemMediaTransportControlsSessionManager`，镜像当前持有媒体会话的应用
 * （Spotify、浏览器等）。本类只做取值与转换，不持有会话对象。
 *
 * 该桥只提供读取能力，没有播放控制导出；控制类指令由 [DesktopMediaKeySender] 以媒体键完成。
 */
internal object DesktopMediaSessionSource {
    /** 无标题时原生侧给出的占位标题，对本机界面无意义。 */
    private const val UNKNOWN_TITLE = "Unknown"

    /**
     * 读取一次会话快照。
     *
     * @return 快照；无会话或库不可用时为 null
     */
    fun read(): Snapshot? {
        val snapshot = WinBridgeNative.mediaSnapshot() ?: return null
        return Snapshot(
            title = snapshot.title.takeIf { it.isNotBlank() && it != UNKNOWN_TITLE },
            artist = snapshot.artist.takeIf { it.isNotBlank() },
            positionMs = snapshot.positionMs,
            durationMs = snapshot.durationMs,
            playing = snapshot.playbackStatus == PlaybackStatus.PLAYING,
            sourceAppId = snapshot.sourceAppId.takeIf { it.isNotBlank() },
            coverDataUrl = coverDataUrl(snapshot.cover),
        )
    }

    /**
     * 封面字节转 data URL。
     *
     * 原生侧给原始图片字节；这里按图片内容的魔数判断 MIME，
     * 未知类型统一按 PNG 标注（Compose 解码器按内容识别，不依赖 MIME）。
     */
    private fun coverDataUrl(cover: ByteArray): String? {
        if (cover.isEmpty()) return null
        val mime =
            when {
                cover.size >= 3 && cover[0] == 0xFF.toByte() && cover[1] == 0xD8.toByte() -> "image/jpeg"
                cover.size >= 8 && cover[0] == 0x89.toByte() && cover[1] == 'P'.code.toByte() -> "image/png"
                else -> "image/png"
            }
        val encoded =
            Base64
                .getEncoder()
                .encodeToString(cover)
        return "data:" + mime + ";base64," + encoded
    }

    /** 一次媒体会话快照。 */
    data class Snapshot(
        val title: String?,
        val artist: String?,
        val positionMs: Long,
        val durationMs: Long,
        val playing: Boolean,
        val sourceAppId: String?,
        val coverDataUrl: String? = null,
    )
}
