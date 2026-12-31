package com.xzyht.notifyrelay.base.util.time

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val timestampFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

actual fun formatTimestampImpl(
    timestamp: Long,
    zoneOffsetMinutes: Int,
): String =
    try {
        Instant
            .ofEpochMilli(timestamp)
            .atOffset(ZoneOffset.ofTotalSeconds(zoneOffsetMinutes * 60))
            .format(timestampFormatter)
    } catch (_: Exception) {
        timestamp.toString()
    }

actual fun currentZoneOffsetMinutes(): Int =
    ZoneId
        .systemDefault()
        .rules
        .getOffset(Instant.ofEpochMilli(System.currentTimeMillis()))
        .totalSeconds / 60
