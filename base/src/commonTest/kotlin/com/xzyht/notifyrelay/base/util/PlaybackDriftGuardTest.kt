package com.xzyht.notifyrelay.base.util

import com.xzyht.notifyrelay.base.util.time.PlaybackDriftGuard
import com.xzyht.notifyrelay.base.util.time.PlaybackPositionTracker
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 偏离判定：只有平台读数与推算值拉开足够距离时才要求立即补发。
 *
 * 阈值存在的意义是避免把采样抖动也算成偏离，否则每轮都会强制上报。
 */
class PlaybackDriftGuardTest {
    @Test
    fun withinThresholdDoesNotResync() {
        // 同一秒内的差异属于采样抖动
        assertFalse(PlaybackDriftGuard.needsResync(10_000L, 10_400L))
        assertFalse(PlaybackDriftGuard.needsResync(10_400L, 10_000L))
    }

    @Test
    fun beyondThresholdResyncs() {
        assertTrue(PlaybackDriftGuard.needsResync(10_000L, 12_000L))
        assertTrue(PlaybackDriftGuard.needsResync(12_000L, 10_000L))
    }

    @Test
    fun exactlyAtThresholdResyncs() {
        assertTrue(PlaybackDriftGuard.needsResync(10_000L, 10_000L + PlaybackDriftGuard.DRIFT_THRESHOLD_MS))
    }

    @Test
    fun unknownPositionNeverResyncs() {
        // 未知位置不能与推算值比较，否则每轮都会误判
        assertFalse(PlaybackDriftGuard.needsResync(-1L, 10_000L))
        assertFalse(PlaybackDriftGuard.needsResync(10_000L, -1L))
    }

    @Test
    fun trackerReportsDriftOnJump() {
        val tracker = PlaybackPositionTracker()
        tracker.estimate(10_000L, true, 1_000L)
        assertFalse(tracker.driftedThisRound, "首轮建基准不算偏离")

        // 读数同步前进：与推算值一致，不偏离
        tracker.estimate(12_000L, true, 3_000L)
        assertFalse(tracker.driftedThisRound, "读数与推算一致时不算偏离")

        // 平台自己跳了 30 秒：推算值约 12 秒，偏离显著
        tracker.estimate(42_000L, true, 5_000L)
        assertTrue(tracker.driftedThisRound, "读数跳变应被判为偏离")
    }

    @Test
    fun resetClearsDrift() {
        val tracker = PlaybackPositionTracker()
        tracker.estimate(10_000L, true, 1_000L)
        tracker.estimate(42_000L, true, 5_000L)
        assertTrue(tracker.driftedThisRound)

        tracker.reset()
        assertFalse(tracker.driftedThisRound, "重置后不应保留上一轮的偏离标记")
    }
}
