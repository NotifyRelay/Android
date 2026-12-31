package com.xzyht.notifyrelay.base.util.time

import kotlinx.datetime.FixedOffsetTimeZone
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.number
import kotlinx.datetime.toInstant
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
        return buildString(OUTPUT_LENGTH) {
            append4(local.year)
            append('-')
            append2(local.month.number)
            append('-')
            append2(local.day)
            append(' ')
            append2(local.hour)
            append(':')
            append2(local.minute)
            append(':')
            append2(local.second)
        }
    }

    private fun StringBuilder.append2(value: Int) {
        append((value / 10 % 10).digitToChar())
        append((value % 10).digitToChar())
    }

    private fun StringBuilder.append4(value: Int) {
        append((value / 1000 % 10).digitToChar())
        append((value / 100 % 10).digitToChar())
        append((value / 10 % 10).digitToChar())
        append((value % 10).digitToChar())
    }

    private const val MIN_OFFSET_MINUTES = -1080
    private const val MAX_OFFSET_MINUTES = 1080
    private const val OUTPUT_LENGTH = 19
}

/**
 * 当前时区相对 UTC 的偏移（分钟）。
 */
@OptIn(ExperimentalTime::class)
fun currentZoneOffsetMinutes(): Int {
    val now = Clock.System.now()
    val local = now.toLocalDateTime(TimeZoneContext.System.currentTimeZone())
    // 本地字段按 UTC 解释所得时刻与原时刻之差即当前时区偏移
    val localAsUtc = LocalDateTime(local.year, local.month, local.day, local.hour, local.minute, local.second, local.nanosecond)
    val offsetSeconds = localAsUtc.toInstant(UtcOffset.ZERO).epochSeconds - now.epochSeconds
    return (offsetSeconds / 60).toInt()
}
