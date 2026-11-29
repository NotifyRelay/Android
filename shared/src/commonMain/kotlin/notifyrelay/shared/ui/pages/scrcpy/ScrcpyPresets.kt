package notifyrelay.shared.ui.pages.scrcpy

import notifyrelay.data.config.ScrcpyPresets

/**
 * 输入文本与预设档位之间的换算。
 *
 * 输入为空或非法时归到第 0 档（通常是「关闭」）；不在预设里的数值取最接近的档位，
 * 使滑杆位置与输入框内容始终对应。
 */
internal fun presetIndexOf(
    raw: String,
    presets: List<Int>,
): Int {
    if (raw.isBlank()) return 0
    val value = raw.toIntOrNull() ?: return 0
    val exact = presets.indexOf(value)
    if (exact >= 0) return exact
    return presets.withIndex().minByOrNull { (_, preset) -> kotlin.math.abs(preset - value) }?.index ?: 0
}

/** 编码器类型标记；只保留 hw / sw 两种可读值。 */
internal fun encoderTypeLabel(raw: String?): String =
    when (raw?.trim()?.lowercase()) {
        "hw" -> "hw"
        "sw" -> "sw"
        else -> ""
    }

/** 最大分辨率档位。 */
internal val maxSizePresets: List<Int> = ScrcpyPresets.MaxSize

/** 最大帧率档位。 */
internal val maxFpsPresets: List<Int> = ScrcpyPresets.MaxFPS

/** 摄像头帧率档位。 */
internal val cameraFpsPresets: List<Int> = ScrcpyPresets.CameraFPS
