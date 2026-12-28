package com.xzyht.notifyrelay.domain.feature.media

/** 接收端会话与本机媒体会话之间的投影与控制映射。 */
object MiPlayReceiverMediaSession {
    /** 接收端当前是否正在承载可展示的媒体会话。 */
    fun isActive(state: MiPlayState): Boolean = isActive(state.phase, state.receiver)

    /** 阶段与接收端信息是否构成活跃媒体会话。 */
    fun isActive(
        phase: MiPlayPhase,
        info: MiPlayReceiverInfo?,
    ): Boolean {
        if (phase != MiPlayPhase.RECEIVING || info == null) return false
        if (info.protocol != MiPlayProtocol.MIPLAY &&
            info.protocol != MiPlayProtocol.AIRPLAY &&
            info.protocol != MiPlayProtocol.DLNA
        ) {
            return false
        }
        return info.sessionActive || info.playable || info.playing
    }

    /** 接收端会话投影为本机媒体会话快照；非活跃时为 null。 */
    fun toSnapshot(
        state: MiPlayState,
        nowMs: Long,
        previous: MediaSessionSnapshot? = null,
    ): MediaSessionSnapshot? = toSnapshot(state.phase, state.receiver, nowMs, previous)

    /** 接收端阶段与信息投影为本机媒体会话快照；非活跃时为 null。 */
    fun toSnapshot(
        phase: MiPlayPhase,
        info: MiPlayReceiverInfo?,
        nowMs: Long,
        previous: MediaSessionSnapshot? = null,
    ): MediaSessionSnapshot? {
        if (!isActive(phase, info) || info == null) return null
        val title = info.title?.takeIf { it.isNotBlank() } ?: fallbackTitle(info.protocol)
        val artist =
            listOfNotNull(
                info.artist?.takeIf { it.isNotBlank() },
                info.sourceName?.takeIf { it.isNotBlank() }?.let { "来自：$it" },
            ).joinToString(" · ").ifBlank { "局域网投送" }
        val packageName = info.protocol.wireName()
        val durationMs = info.durationMs.takeIf { it > 0L }
        val positionMs = info.positionMs.takeIf { it >= 0L }
        val sameTrack =
            previous != null &&
                previous.packageName == packageName &&
                previous.title == title &&
                previous.artist == artist &&
                previous.durationMs == durationMs
        val positionChanged = previous == null || previous.positionMs != positionMs
        val playingChanged = previous == null || previous.isPlaying != info.playing
        val sampledAtMs =
            when {
                !sameTrack || positionChanged || playingChanged -> nowMs
                else -> previous.sampledAtMs.takeIf { it > 0L } ?: nowMs
            }
        return MediaSessionSnapshot(
            packageName = packageName,
            title = title,
            artist = artist,
            album = info.album?.takeIf { it.isNotBlank() },
            coverUrl = info.artwork?.takeIf { it.isNotBlank() },
            positionMs = positionMs,
            durationMs = durationMs,
            isPlaying = info.playing,
            sampledAtMs = sampledAtMs,
            songKey = listOf(packageName, title, artist, info.durationMs.toString()).joinToString("\u0001"),
        )
    }

    /** 把通用媒体控制动作映射为接收端控制动作；不可控制时返回 null。 */
    fun toControlAction(
        state: MiPlayState,
        action: MediaControlAction,
    ): MiPlayControlAction? {
        if (!isActive(state)) return null
        val info = state.receiver ?: return null
        if (!info.playable) return null
        return when (action) {
            MediaControlAction.PLAY_PAUSE -> MiPlayControlAction.TOGGLE
            MediaControlAction.PREVIOUS -> MiPlayControlAction.PREVIOUS
            MediaControlAction.NEXT -> MiPlayControlAction.NEXT
        }
    }

    /** 接收端协议对应的媒体包名，供对端区分来源协议。 */
    private fun MiPlayProtocol.wireName(): String =
        when (this) {
            MiPlayProtocol.MIPLAY, MiPlayProtocol.MI_CONNECT -> "miplay"
            MiPlayProtocol.AIRPLAY -> "airplay"
            MiPlayProtocol.DLNA -> "dlna"
            MiPlayProtocol.UNKNOWN -> "miplay"
        }

    private fun fallbackTitle(protocol: MiPlayProtocol): String =
        when (protocol) {
            MiPlayProtocol.AIRPLAY -> "AirPlay 音频"
            MiPlayProtocol.DLNA -> "DLNA 音频"
            else -> "MiPlay 音频"
        }
}
