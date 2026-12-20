package com.xzyht.notifyrelay.shared.ui.common.format

/**
 * 设备在线状态的中文文案。
 *
 * 设备列表、分享目标与应用内其它列出设备的界面都用这一句话表达在线状态。
 *
 * @param online 设备是否在线。
 * @returns 「在线」或「离线」。
 */
fun deviceOnlineText(online: Boolean): String = if (online) "在线" else "离线"

/**
 * 字节数转为便于阅读的容量文本。
 *
 * 采用 1024 进制并按量级保留一位小数，仅用于界面展示。
 */
fun bytesToReadable(bytes: Long): String {
    if (bytes < 1024) return bytes.toString() + " B"
    val units = listOf("KB", "MB", "GB")
    var value = bytes.toDouble() / 1024
    var unitIndex = 0
    while (value >= 1024 && unitIndex < units.lastIndex) {
        value /= 1024
        unitIndex++
    }
    val rounded = (value * 10).toLong() / 10.0
    return rounded.toString() + " " + units[unitIndex]
}
