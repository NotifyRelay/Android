package com.xzyht.notifyrelay.base.util

import com.xzyht.notifyrelay.base.util.time.PlaybackPosition
import com.xzyht.notifyrelay.base.util.time.PlaybackPositionTracker
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * 拖动进度条（跳转）在推算层的表现。
 *
 * 播放中与暂停中两种情形都要能反映新位置。
 */
class PlaybackSeekTest {
    @Test
    fun seekWhilePlayingTakesNewPosition() {
        // 快照位置由平台更新为跳转后的 90s，快照时刻为此刻
        val pos =
            PlaybackPosition.predict(
                positionMs = 90_000L,
                reportedAtMs = 10_000L,
                playing = true,
                speed = 1f,
                nowMs = 10_000L,
            )
        println("SEEK playing=" + pos)
        assertEquals(90_000L, pos)
    }

    @Test
    fun seekWhilePausedTakesNewPosition() {
        // 暂停态拖到 90s：快照位置更新，不再推进
        val pos =
            PlaybackPosition.predict(
                positionMs = 90_000L,
                reportedAtMs = 10_000L,
                playing = false,
                speed = 1f,
                nowMs = 20_000L,
            )
        println("SEEK paused=" + pos)
        assertEquals(90_000L, pos)
    }

    @Test
    fun trackerTakesSeekWhilePaused() {
        val tracker = PlaybackPositionTracker()
        tracker.estimate(10_000L, false, 1_000L)
        // 暂停中拖动到 90s
        val pos = tracker.estimate(90_000L, false, 5_000L)
        println("SEEK trackerPaused=" + pos)
        assertEquals(90_000L, pos)
    }

    @Test
    fun trackerTakesSeekBackwardWhilePlaying() {
        val tracker = PlaybackPositionTracker()
        tracker.estimate(90_000L, true, 1_000L)
        // 播放中往回拖到 10s：跳转是正确行为，必须立即生效
        val pos = tracker.estimate(10_000L, true, 5_000L)
        println("SEEK trackerBackPlaying=" + pos)
        assertEquals(10_000L, pos)
    }

    @Test
    fun trackerTakesSeekForwardWhilePlaying() {
        val tracker = PlaybackPositionTracker()
        tracker.estimate(10_000L, true, 1_000L)
        // 播放中往前拖到 90s，随后按新位置继续推进
        assertEquals(90_000L, tracker.estimate(90_000L, true, 5_000L))
        assertEquals(93_000L, tracker.estimate(90_000L, true, 8_000L))
    }

    @Test
    fun staleReadingStillKeepsExtrapolatedPosition() {
        val tracker = PlaybackPositionTracker()
        tracker.estimate(10_000L, true, 1_000L)
        // 播放中读数未刷新
        assertEquals(16_000L, tracker.estimate(10_000L, true, 7_000L))
        // 暂停且读数仍是旧值：应保留推算到的 16s，不回退
        assertEquals(16_000L, tracker.estimate(10_000L, false, 7_000L))
    }

    @Test
    fun trackerTakesSeekBackwardWhilePaused() {
        val tracker = PlaybackPositionTracker()
        tracker.estimate(90_000L, false, 1_000L)
        // 暂停中往回拖到 10s
        val pos = tracker.estimate(10_000L, false, 5_000L)
        println("SEEK trackerBack=" + pos)
        assertEquals(10_000L, pos)
    }
}
