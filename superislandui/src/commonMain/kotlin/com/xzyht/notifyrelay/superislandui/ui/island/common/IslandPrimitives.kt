package com.xzyht.notifyrelay.superislandui.ui.island.common

import androidx.compose.ui.graphics.Color
import com.xzyht.notifyrelay.base.util.text.ColorUtils

/** 大岛模板的统一取色入口。 */
object IslandColor {
    /**
     * 按主题取浅色/深色配色，两份都缺省时用 [fallback]。
     *
     * @param light 浅色主题颜色文本。
     * @param dark 深色主题颜色文本。
     * @param preferDark 当前是否深色主题。
     * @param fallback 两份都缺省时的兜底颜色。
     */
    fun pick(
        light: String?,
        dark: String?,
        preferDark: Boolean,
        fallback: Int,
    ): Color = Color((if (preferDark) ColorUtils.parseColor(dark) else ColorUtils.parseColor(light)) ?: fallback)
}

/** 大岛模板的图文间距常量。 */
object IslandGap {
    /** 图文行内图标与文本之间的基准间距。 */
    val Inline: androidx.compose.ui.unit.Dp = IslandMetrics.BASE_UNIT * 0.083f

    /** 图文行内相邻图标之间的基准间距。 */
    val Icon: androidx.compose.ui.unit.Dp = IslandMetrics.BASE_UNIT * 0.125f

    /** 上下文本行之间的基准间距。 */
    val Row: androidx.compose.ui.unit.Dp = IslandMetrics.BASE_UNIT * 0.042f
}
