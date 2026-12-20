package com.xzyht.notifyrelay.base.util.time

/**
 * 带进度信息的媒体快照。
 *
 * 播放位置、总时长、播放态与采样时刻是推算所需的最小集合；两个承载（媒体控制端口的
 * 会话快照、超级岛的展示数据）字段相同，因此推算入口在这里统一，各自只提供字段。
 */
interface PlaybackProgressSource {
    /** 采样时的播放位置（毫秒）；null 表示无进度信息。 */
    val positionMs: Long?

    /** 曲目总时长（毫秒）；null 表示未知或直播。 */
    val durationMs: Long?

    /** 采样时刻是否在播放。 */
    val isPlaying: Boolean

    /** [positionMs] 的采样时刻（epoch 毫秒）；0 表示未标注，按不推进处理。 */
    val sampledAtMs: Long
}

/**
 * 按计时器口径推算 [nowMs] 时刻的播放位置。
 *
 * 播放中自采样时刻起按经过时间推进，暂停则停在采样位置；两者都截到 [durationMs]。
 *
 * @param nowMs 当前时刻（epoch 毫秒）
 * @returns 推算位置；无进度信息时为 null
 */
fun PlaybackProgressSource.positionAt(nowMs: Long): Long? {
    val base = positionMs ?: return null
    return PlaybackProgress.positionAt(base, durationMs, isPlaying, sampledAtMs, nowMs)
}

/**
 * 按计时器口径推算 [nowMs] 时刻的进度比例（0~1）。
 *
 * @param nowMs 当前时刻（epoch 毫秒）
 * @returns 进度比例；无位置或时长未知时为 null
 */
fun PlaybackProgressSource.progressFractionAt(nowMs: Long): Float? {
    val base = positionMs ?: return null
    return PlaybackProgress.fractionAt(base, durationMs, isPlaying, sampledAtMs, nowMs)
}

/**
 * 播放进度的本地推算。
 *
 * 媒体进度按超级岛计时器口径传递：发送端给出「归零时刻 + 采样时刻 + 播放态 + 总时长」，
 * 接收端把基准换算到本地时钟后推进，因此发送端不必按进度高频推送。
 *
 * 推算规则与计时器组件一致：播放中取「采样位置 + 经过时间」，暂停则停在采样位置，
 * 两者都以总时长为上限。
 */
object PlaybackProgress {
    /**
     * 推算 [nowMs] 时刻的播放位置。
     *
     * @param positionMs 采样位置（毫秒）
     * @param durationMs 总时长（毫秒）；非正表示未知或直播，此时不设上限
     * @param isPlaying 采样时刻是否在播放
     * @param sampledAtMs 采样时刻（epoch 毫秒）；非正表示未标注，不推进
     * @param nowMs 当前时刻（epoch 毫秒）
     * @return 推算位置；总时长未知时返回采样位置的截断值
     */
    fun positionAt(
        positionMs: Long,
        durationMs: Long?,
        isPlaying: Boolean,
        sampledAtMs: Long,
        nowMs: Long,
    ): Long {
        val base = positionMs.coerceAtLeast(0L)
        val total = durationMs?.takeIf { it > 0L } ?: return base
        val advanced =
            if (isPlaying && sampledAtMs > 0L) {
                base + (nowMs - sampledAtMs).coerceAtLeast(0L)
            } else {
                base
            }
        return advanced.coerceIn(0L, total)
    }

    /**
     * 推算 [nowMs] 时刻的进度比例。
     *
     * @return 0~1；总时长未知时为 null
     */
    fun fractionAt(
        positionMs: Long,
        durationMs: Long?,
        isPlaying: Boolean,
        sampledAtMs: Long,
        nowMs: Long,
    ): Float? {
        val total = durationMs?.takeIf { it > 0L } ?: return null
        val current = positionAt(positionMs, total, isPlaying, sampledAtMs, nowMs)
        return (current.toFloat() / total).coerceIn(0f, 1f)
    }
}
