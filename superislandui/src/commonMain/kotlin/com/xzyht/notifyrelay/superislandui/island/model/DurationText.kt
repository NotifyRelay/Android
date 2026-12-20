package com.xzyht.notifyrelay.superislandui.island.model

/**
 * 把时长（毫秒）格式化为补零的分秒文本：`mm:ss`，有小时时为 `hh:mm:ss`。
 * 非正数按 0 处理。
 */
internal fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = totalSeconds % 3600 / 60
    val seconds = totalSeconds % 60
    val tail = minutes.toString().padStart(2, '0') + ":" + seconds.toString().padStart(2, '0')
    return if (hours > 0) hours.toString().padStart(2, '0') + ":" + tail else tail
}
