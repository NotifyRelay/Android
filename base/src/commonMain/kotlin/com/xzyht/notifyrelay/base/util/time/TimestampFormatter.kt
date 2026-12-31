package com.xzyht.notifyrelay.base.util.time

/**
 * 时间戳格式化的唯一实现。
 *
 * 输出固定为 `yyyy-MM-dd HH:mm:ss`，按 [currentZoneOffsetMinutes] 给出的本地时区呈现；
 * 异常时回退为时间戳字面量。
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
    ): String = formatTimestampImpl(timestamp, zoneOffsetMinutes)
}

/** 按给定分钟偏移格式化；无法格式化时返回时间戳字面量。 */
expect fun formatTimestampImpl(
    timestamp: Long,
    zoneOffsetMinutes: Int,
): String
