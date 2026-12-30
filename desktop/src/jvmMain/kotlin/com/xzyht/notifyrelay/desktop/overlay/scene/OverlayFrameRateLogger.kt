package com.xzyht.notifyrelay.desktop.overlay.scene

import com.xzyht.notifyrelay.base.log.Logger
import java.util.Locale

/**
 * 录制帧率统计。
 *
 * 位图路径按帧推进时间，帧率掉到个位数时收起与滚动会看着像静止。
 * 仅在帧率异常（低于 [LOW_FPS_THRESHOLD]）或内容高度变化时输出日志，
 * 稳态周期不落盘。
 */
internal class OverlayFrameRateLogger {
    /** 上一统计窗口内的帧数与起始时刻。 */
    private var statFrames = 0
    private var statSince = System.currentTimeMillis()

    /** 上次记录时的内容高度。 */
    private var lastVisibleHeight = -1

    /** 记录一次录制帧。 */
    fun record() {
        statFrames += 1
    }

    /** 输出一次帧率与内容高度；仅帧率低于阈值或内容高度变化时记录。 */
    fun logFrameRate(visibleHeight: Int) {
        val now = System.currentTimeMillis()
        val elapsed = now - statSince
        if (elapsed < FRAME_STAT_INTERVAL_MS) return
        val fps = statFrames * 1000f / elapsed
        val lowFps = fps < LOW_FPS_THRESHOLD
        val heightChanged = visibleHeight != lastVisibleHeight
        if (lowFps || heightChanged) {
            lastVisibleHeight = visibleHeight
            Logger.i(
                TAG,
                "event=overlay_frame_rate fps=" + String.format(Locale.ROOT, "%.1f", fps) +
                    " content_height=" + visibleHeight,
            )
        }
        statFrames = 0
        statSince = now
    }

    private companion object {
        private const val TAG = "OverlaySceneBridge"

        /** 帧率统计窗口；仅用于判断异常，不随窗口周期打日志。 */
        private const val FRAME_STAT_INTERVAL_MS = 2_000L

        /** 低于该帧率视为异常并记录。 */
        private const val LOW_FPS_THRESHOLD = 10.0f
    }
}
