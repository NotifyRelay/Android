package com.xzyht.notifyrelay.base.util.time

import kotlinx.datetime.FixedOffsetTimeZone
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.format.char
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * 时间戳格式化的唯一实现。
 *
 * 输出固定为 `yyyy-MM-dd HH:mm:ss`，按 [currentZoneOffsetMinutes] 给出的本地时区呈现；
 * 偏移超出有效范围时回退为时间戳字面量。
 */
object TimestampFormatter {
    private val formatter =
        LocalDateTime.Format {
            year()
            char('-')
            monthNumber()
            char('-')
            day()
            char(' ')
            hour()
            char(':')
            minute()
            char(':')
            second()
        }

    /**
     * 格式化毫秒时间戳。
     *
     * @param timestamp 毫秒时间戳
     * @param zoneOffsetMinutes 相对 UTC 的时区偏移（分钟），默认取当前系统时区
     */
    fun format(
        timestamp: Long,
        zoneOffsetMinutes: Int = currentZoneOffsetMinutes(),
    ): String {
        if (zoneOffsetMinutes < MIN_OFFSET_MINUTES || zoneOffsetMinutes > MAX_OFFSET_MINUTES) return timestamp.toString()
        val zone = FixedOffsetTimeZone(UtcOffset(seconds = zoneOffsetMinutes * 60))
        val local = Instant.fromEpochMilliseconds(timestamp).toLocalDateTime(zone)
        return formatter.format(local)
    }

    private const val MIN_OFFSET_MINUTES = -1080
    private const val MAX_OFFSET_MINUTES = 1080
}

/**
 * 当前时区相对 UTC 的偏移（分钟）。
 */
@OptIn(ExperimentalTime::class)
fun currentZoneOffsetMinutes(): Int {
    val zone = TimeZoneContext.System.currentTimeZone()
    return zone.offsetAt(Clock.System.now()).totalSeconds / 60
}
