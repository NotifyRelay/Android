package com.xzyht.notifyrelay.base.util

import com.xzyht.notifyrelay.base.util.time.PlaybackPositionTracker
import com.xzyht.notifyrelay.base.util.time.PlaybackProgress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 暂停路径的进度连续性。
 *
 * SMTC 在暂停后仍可能读到「上一次上报的位置」，若此时以该读数为新基准，
 * 位置会从暂停前的推算值回退，表现为百分比比实际少、几乎到不了 100%。
 */
class PlaybackPauseRegressionTest {
    @Test
    fun pauseKeepsExtrapolatedPositionWhenReadingIsStale() {
        val tracker = PlaybackPositionTracker()
        // 10s 处开始播放
        tracker.estimate(10_000L, true, 1_000L)
        // 6 秒后仍在播放，读数未变（SMTC 未上报新位置）
        assertEquals(16_000L, tracker.estimate(10_000L, true, 7_000L))

        // 此时暂停：SMTC 的读数可能仍是旧的 10s
        // 若以 10s 重建基准，位置会从 16s 退回到 10s
        val atPause = tracker.estimate(10_000L, false, 7_000L)
        println("PAUSE staleReadingPaused=" + atPause)
        assertEquals(16_000L, atPause, "暂停时应保留暂停前推算到的位置，而不是退回旧读数")
    }

    @Test
    fun pauseKeepsPositionWhenReadingFresh() {
        val tracker = PlaybackPositionTracker()
        tracker.estimate(10_000L, true, 1_000L)
        // 平台给出了新读数 16s 并同时暂停：两者一致，不应回退
        val atPause = tracker.estimate(16_000L, false, 7_000L)
        println("PAUSE freshReadingPaused=" + atPause)
        assertEquals(16_000L, atPause)
    }

    @Test
    fun progressReachesFullAtDuration() {
        val total = 200_000L
        // 播放到 199 秒后暂停：比例应接近 1
        val f = PlaybackProgress.fractionAt(199_000L, total, true, 1_000L, 2_000L)
        println("PAUSE fractionAt199=" + f)
        assertTrue(f != null && f > 0.99f, "接近结尾时比例应接近 1")
    }

    /**
     * 暂停后退步现象的完整链条：暂停时读数回退导致比例倒退。
     *
     * 这是「暂停后百分比比实际少」的直接成因。
     */
    @Test
    fun pauseDoesNotRegressFraction() {
        val total = 200_000L
        val tracker = PlaybackPositionTracker()

        // 播放中：10s 处读数，6 秒后推算到 16s
        tracker.estimate(10_000L, true, 1_000L)
        val posBeforePause = tracker.estimate(10_000L, true, 7_000L)
        val fractionBefore = PlaybackProgress.fractionAt(posBeforePause, total, true, 7_000L, 7_000L)

        // 暂停：读数仍是旧的 10s
        val posAtPause = tracker.estimate(10_000L, false, 7_000L)
        val fractionAtPause = PlaybackProgress.fractionAt(posAtPause, total, false, 7_000L, 7_000L)

        println("PAUSE before=" + fractionBefore + " atPause=" + fractionAtPause)
        assertTrue(
            fractionAtPause != null && fractionBefore != null && fractionAtPause >= fractionBefore,
            "暂停不应让百分比倒退",
        )
    }
}
