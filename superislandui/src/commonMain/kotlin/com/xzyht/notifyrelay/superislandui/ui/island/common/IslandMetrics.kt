package com.xzyht.notifyrelay.superislandui.ui.island.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xzyht.notifyrelay.base.util.text.ColorUtils
import kotlin.math.sqrt

/**
 * 超级岛 UI 比例基准。
 *
 * 所有卡片、组件、按钮的尺寸与字号都由同一个基准推导，不再各写一个尺寸值：
 * 比例由参考卡片的实测尺寸相对 [BASE_UNIT] 推出，见 REF_* 常量。
 */
object IslandMetrics {
    /** 比例基准：一次缩放的唯一入口。 */
    val BASE_UNIT: Dp = 96.dp

    /** 正文（主文本）字号。 */
    val TITLE_FONT: TextUnit get() = (BASE_UNIT.value * TITLE_RATIO).sp

    /** 次要文本字号。 */
    val BODY_FONT: TextUnit get() = (BASE_UNIT.value * BODY_RATIO).sp

    /** 更小一档的注释文本字号。 */
    val CAPTION_FONT: TextUnit get() = (BASE_UNIT.value * CAPTION_RATIO).sp

    /** 圆形按钮边长上限。 */
    val BUTTON_SIZE: Dp get() = BASE_UNIT * BUTTON_RATIO

    /** 图标边长（功能图标、识别图形基档）。 */
    val ICON_SIZE: Dp get() = BASE_UNIT * ICON_RATIO

    /**
     * 主图块边长：IM 头像、封面、动画文本图标与右侧进度按钮共用同一尺寸。
     *
     * 模板里右侧的进度按钮与左侧 IM 头像是同一块图位，只是镜像放置，
     * 两者必须等大等高，故由同一常量给出。
     */
    val FIGURE_SIZE: Dp get() = BASE_UNIT * FIGURE_RATIO

    /** 卡片内容留白：0.293R，R 为卡片圆角。 */
    fun contentInset(cornerRadius: Dp): Dp = cornerRadius * CONTENT_INSET_RATIO

    /** 参考卡片的实测尺寸：比例全部由这组值相对 [BASE_UNIT] 推出。 */
    private const val REF_TITLE_SP = 20f
    private const val REF_BODY_SP = 14f
    private const val REF_CAPTION_SP = 11f
    private const val REF_BUTTON_DP = 44f
    private const val REF_ICON_DP = 20f
    private const val REF_FIGURE_DP = 60f

    /** 正文/次要文本相对基准的比例：参考尺寸除以 [BASE_UNIT]。 */
    val TITLE_RATIO: Float get() = REF_TITLE_SP / BASE_UNIT.value
    val BODY_RATIO: Float get() = REF_BODY_SP / BASE_UNIT.value
    val CAPTION_RATIO: Float get() = REF_CAPTION_SP / BASE_UNIT.value
    val BUTTON_RATIO: Float get() = REF_BUTTON_DP / BASE_UNIT.value
    val ICON_RATIO: Float get() = REF_ICON_DP / BASE_UNIT.value

    /** 主图块相对基准的比例。 */
    val FIGURE_RATIO: Float get() = REF_FIGURE_DP / BASE_UNIT.value

    /**
     * 内容内缩相对圆角半径的比例。
     *
     * 内接于角落 1/4 圆的内容矩形，在两侧都贴到圆弧时内缩量为 R(1 − 1/√2)。
     */
    val CONTENT_INSET_RATIO: Float get() = 1f - 1f / sqrt(2f)

    /** 按钮字号相对按钮高度的比例。 */
    const val BUTTON_TEXT_RATIO = 0.36f

    /** 按钮内边距与间距相对按钮高度的比例。 */
    const val BUTTON_PADDING_RATIO = 0.45f
    const val BUTTON_GAP_RATIO = 0.18f

    /** 进度环线宽相对按钮尺寸的比例。 */
    const val PROGRESS_STROKE_RATIO = 0.06f
}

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
    val Inline: Dp = IslandMetrics.BASE_UNIT * 0.083f

    /** 图文行内相邻图标之间的基准间距。 */
    val Icon: Dp = IslandMetrics.BASE_UNIT * 0.125f

    /** 上下文本行之间的基准间距。 */
    val Row: Dp = IslandMetrics.BASE_UNIT * 0.042f
}
