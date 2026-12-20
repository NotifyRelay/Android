package com.xzyht.notifyrelay.desktop.overlay.scene

import com.xzyht.notifyrelay.base.log.Logger
import java.util.Locale

/**
 * 录制帧率统计。
 *
 * 每两秒输出一次录制帧率与内容高度：位图路径按帧推进时间，帧率掉到个位数时
 * 收起与滚动会看着像静止，该日志用于区分「组合没推进」与「帧没推出去」。
 */
internal class OverlayFrameRateLogger {
    /** 上一统计窗口内的帧数与起始时刻。 */
    private var statFrames = 0
    private var statSince = System.currentTimeMillis()

    /** 记录一次录制帧。 */
    fun record() {
        statFrames += 1
    }

    /** 输出一次帧率与内容高度。 */
    fun logFrameRate(visibleHeight: Int) {
        val now = System.currentTimeMillis()
        val elapsed = now - statSince
        if (elapsed < FRAME_STAT_INTERVAL_MS) return
        val fps = statFrames * 1000f / elapsed
        Logger.d(TAG, "录制帧率=" + String.format(Locale.ROOT, "%.1f", fps) + " fps 内容高度=" + visibleHeight)
        statFrames = 0
        statSince = now
    }

    private companion object {
        private const val TAG = "OverlaySceneBridge"

        /** 帧率统计窗口。 */
        private const val FRAME_STAT_INTERVAL_MS = 2_000L
    }
}
