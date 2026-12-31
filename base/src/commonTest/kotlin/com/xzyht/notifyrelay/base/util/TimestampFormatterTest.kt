package com.xzyht.notifyrelay.base.util

import com.xzyht.notifyrelay.base.util.time.TimestampFormatter
import kotlin.test.Test
import kotlin.test.assertEquals

/** 时间戳格式化：固定输出格式、按给定时区偏移呈现。 */
class TimestampFormatterTest {
    @Test
    fun formatsUtcEpoch() {
        assertEquals("1970-01-01 00:00:00", TimestampFormatter.format(0L, 0))
    }

    @Test
    fun appliesPositiveZoneOffset() {
        assertEquals("1970-01-01 08:00:00", TimestampFormatter.format(0L, 480))
    }

    @Test
    fun appliesNegativeZoneOffsetAcrossDayBoundary() {
        assertEquals("1969-12-31 19:00:00", TimestampFormatter.format(0L, -300))
    }

    @Test
    fun formatsLeapDayIncludingSubSeconds() {
        assertEquals("2000-02-29 12:34:56", TimestampFormatter.format(951827696000L, 0))
        assertEquals("2024-02-29 14:12:11", TimestampFormatter.format(1709215931000L, 0))
    }

    @Test
    fun rejectsOutOfRangeZoneOffsetAsLiteral() {
        assertEquals("0", TimestampFormatter.format(0L, 2000))
    }

    @Test
    fun currentZoneOffsetIsWithinValidRange() {
        val offset =
            com.xzyht.notifyrelay.base.util.time
                .currentZoneOffsetMinutes()
        assertEquals(true, offset in -1080..1080)
    }
}
