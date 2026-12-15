package com.xzyht.notifyrelay.feature.media.session

import com.xzyht.notifyrelay.base.util.time.TimerClock
import com.xzyht.notifyrelay.core.NativeCore
import org.json.JSONObject

/** 远端媒体报文解析后的会话字段，进度已换算到本地时钟。 */
internal data class RemoteMediaInboundFrame(
    val isEnd: Boolean,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val coverUrl: String,
    val timestamp: Long,
    val progressPositionMs: Long?,
    val progressPlaying: Boolean,
    val progressSampledAtMs: Long,
    val progressDurationMs: Long?,
)

/**
 * 远端媒体报文到会话字段的解析。
 *
 * 报文结构由 Rust `NativeCore.parseMediaInbound` 解析与归一化；本对象负责缺省值、
 * 时间戳回退与进度计时基准的本地换算。
 */
internal object RemoteMediaInboundParser {
    /** 解析一条媒体报文；报文无法解析时返回 null。 */
    fun parse(
        json: JSONObject,
        nowMs: Long,
    ): RemoteMediaInboundFrame? {
        val parsed =
            try {
                NativeCore.parseMediaInbound(json.toString())
            } catch (_: Exception) {
                null
            } ?: return null

        if (parsed.isEnd) {
            return RemoteMediaInboundFrame(
                isEnd = true,
                packageName = "",
                appName = "",
                title = "",
                text = "",
                coverUrl = "",
                timestamp = nowMs,
                progressPositionMs = null,
                progressPlaying = false,
                progressSampledAtMs = 0L,
                progressDurationMs = null,
            )
        }

        val timeRaw = parsed.time
        val timestamp = if (timeRaw == 0L) nowMs else timeRaw
        // 进度按超级岛计时器口径：总时长决定能否推进，timerWhen 为位置归零时刻。
        // 接收端按本地时钟推算，发送端只在标题/专辑变更与固定周期推送。
        val timerTotal = parsed.timerTotal
        // 基准换算到本地时钟（与超级岛计时器同一实现）：对端两个时间戳之差是已计时长，
        // 直接拿对端时间戳当基准会把两端时钟偏差算进进度，播放时偏大、暂停时回落到真实值。
        val progressTimerType = parsed.timerType
        val progressBase =
            if (timerTotal > 0L) {
                TimerClock.rebase(
                    progressTimerType,
                    parsed.timerWhen,
                    parsed.timerSystemCurrent,
                    nowMs,
                )
            } else {
                null
            }
        val progressPositionMs = progressBase?.let { (it.currentMs - it.whenMs).coerceIn(0L, timerTotal) }
        val progressPlaying = progressTimerType == 1
        val progressSampledAtMs = progressBase?.currentMs ?: 0L
        val progressDurationMs = if (progressPositionMs != null) timerTotal else null

        return RemoteMediaInboundFrame(
            isEnd = false,
            packageName = parsed.packageName.orEmpty(),
            appName = parsed.appName.orEmpty(),
            title = parsed.title.orEmpty(),
            text = parsed.text.orEmpty(),
            coverUrl = parsed.coverImage.orEmpty(),
            timestamp = timestamp,
            progressPositionMs = progressPositionMs,
            progressPlaying = progressPlaying,
            progressSampledAtMs = progressSampledAtMs,
            progressDurationMs = progressDurationMs,
        )
    }
}
