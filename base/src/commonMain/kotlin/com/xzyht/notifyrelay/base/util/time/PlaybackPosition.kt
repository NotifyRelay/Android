package com.xzyht.notifyrelay.base.util.time

/**
 * 播放位置推算。
 *
 * 平台给的位置多是「快照 + 上报时刻」：播放器只在状态变更时上报，播放中该值不随时间前进。
 * 直接把它当「此刻位置」会上报旧值，接收端每轮重算基准都退回旧位置。
 * 本文件把两类来源统一到同一条推算规则：
 * - 平台能给出快照时刻与速率时用 [predict]（安卓 PlaybackState 即如此）；
 * - 只能轮询读数、没有速率时用 [PlaybackPositionTracker]，在读数变化处建基准、按经过时间推进
 *   （桌面 SMTC 只能如此）。
 */
object PlaybackPosition {
    /**
     * 由快照推算 [nowMs] 时刻的播放位置。
     *
     * @param positionMs 快照位置（毫秒）
     * @param reportedAtMs 快照时刻（与 [nowMs] 同一时钟）
     * @param playing 快照时刻是否在播放
     * @param speed 播放速率；非正按 1 处理
     * @param nowMs 推算时刻
     * @return 推算位置；快照位置未知（负数）时返回 -1
     */
    fun predict(
        positionMs: Long,
        reportedAtMs: Long,
        playing: Boolean,
        speed: Float,
        nowMs: Long,
    ): Long {
        if (positionMs < 0L) return -1L
        val base = positionMs.coerceAtLeast(0L)
        if (!playing) return base
        val rate = speed.takeIf { it > 0f } ?: 1f
        val elapsed = (nowMs - reportedAtMs).coerceAtLeast(0L)
        return (base + (elapsed * rate).toLong()).coerceAtLeast(0L)
    }
}

/**
 * 轮询来源的位置推算。
 *
 * 读数变化（跳转、暂停定位、换曲）时以该次读数为新基准；读数未变化时按经过时间线性推进。
 * 跨进程拿不到播放速率，按常速推进。同一实例只服务一个会话。
 */
class PlaybackPositionTracker {
    private var anchorPositionMs = -1L
    private var anchorAtMs = 0L
    private var lastReportedPositionMs = -1L

    /**
     * 本轮读数是否显著偏离推算值。
     *
     * 每轮 [estimate] 重新计算：读数与「按上次基准推算到本轮时刻」的位置比较，
     * 超过 [PlaybackDriftGuard.DRIFT_THRESHOLD_MS] 即置位。
     * 调用方据此在本轮立即补发，而不必等到下个轮询周期。
     */
    var driftedThisRound: Boolean = false
        private set

    /**
     * 推算 [nowMs] 时刻的播放位置。
     *
     * @param reportedPositionMs 本轮读到的位置（毫秒）；未知为负数
     * @param playing 本轮读到的播放态
     * @param nowMs 本轮读数时刻（毫秒）
     * @return 推算位置；读数未知时返回 -1
     */
    fun estimate(
        reportedPositionMs: Long,
        playing: Boolean,
        nowMs: Long,
    ): Long {
        driftedThisRound = false
        if (reportedPositionMs < 0L) {
            reset()
            return -1L
        }

        if (anchorPositionMs < 0L) {
            // 首次读数：建立基准
            anchorPositionMs = reportedPositionMs
            anchorAtMs = nowMs
            lastReportedPositionMs = reportedPositionMs
            return anchorPositionMs
        }

        // 偏离判定用「按上次基准推算到本轮时刻」的位置：读数与它比较才能反映
        // 平台是否自己跳了位置，而不是把正常的经过时间算成偏离。
        val predicted =
            if (anchorAtMs > 0L) {
                anchorPositionMs + (nowMs - anchorAtMs).coerceAtLeast(0L)
            } else {
                anchorPositionMs
            }
        driftedThisRound = PlaybackDriftGuard.needsResync(reportedPositionMs, predicted)

        if (!playing) {
            // 暂停：读数变化即为跳转（用户拖动进度条），直接采用——
            // 取「较大者」只能前进不能后退，往回拖会被丢弃。
            // 读数未变说明平台尚未刷新，沿用基准时刻推算到的位置，避免回退。
            val frozen =
                if (reportedPositionMs != lastReportedPositionMs) {
                    reportedPositionMs
                } else if (anchorAtMs > 0L) {
                    anchorPositionMs + (nowMs - anchorAtMs).coerceAtLeast(0L)
                } else {
                    anchorPositionMs
                }
            // 冻结：anchorAtMs 归零表示不再外推，否则重复调用会让位置一直前移
            anchorPositionMs = frozen
            anchorAtMs = 0L
            lastReportedPositionMs = reportedPositionMs
            return frozen
        }

        // 从暂停恢复：基准位置已是当前位置，从此刻重新计时
        if (anchorAtMs <= 0L) anchorAtMs = nowMs

        // 播放中读数变化（跳转、换曲）：从新读数重新计时
        if (reportedPositionMs != lastReportedPositionMs) {
            anchorPositionMs = reportedPositionMs
            anchorAtMs = nowMs
            lastReportedPositionMs = reportedPositionMs
        }

        return (anchorPositionMs + (nowMs - anchorAtMs)).coerceAtLeast(0L)
    }

    /** 会话结束或不可读时清空基准。 */
    fun reset() {
        anchorPositionMs = -1L
        anchorAtMs = 0L
        lastReportedPositionMs = -1L
        driftedThisRound = false
    }
}
