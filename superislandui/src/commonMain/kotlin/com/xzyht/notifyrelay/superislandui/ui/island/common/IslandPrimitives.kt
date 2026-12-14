package com.xzyht.notifyrelay.superislandui.ui.island.common
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import com.xzyht.notifyrelay.base.util.image.SuperIslandImageUtils
import com.xzyht.notifyrelay.base.util.text.ColorUtils
import top.yukonga.miuix.kmp.basic.Text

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

/** 大岛模板的统一单行文本：解析简单 HTML 后按给定配色与字号渲染。 */
@Composable
fun IslandText(
    text: String,
    color: Color,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight? = null,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    Text(
        text = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString(text),
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        maxLines = maxLines,
        overflow = overflow,
        modifier = modifier,
    )
}

/**
 * 大岛模板的统一图标：按 url 加载位图并裁圆角；url 为空或解码失败时不渲染。
 *
 * @param url 图片地址；为空时不渲染。
 * @param size 图标边长。
 * @param corner 圆角半径。
 * @param modifier 施加于图标的修饰符。
 */
@Composable
fun IslandIcon(
    url: String?,
    size: Dp,
    corner: Dp,
    modifier: Modifier = Modifier,
) {
    if (url.isNullOrEmpty()) return
    rememberSuperIslandImagePainter(url)?.let { painter ->
        Image(
            painter = painter,
            contentDescription = null,
            modifier = modifier.size(size).clip(RoundedCornerShape(corner)),
        )
    }
}

/**
 * 大岛模板的图文行：图标在左、文本在右，图标缺失时文本不缩进。
 *
 * @param iconKey 图片键；由调用方经 [resolveIconUrl] 解析后的 url 传入。
 * @param text 右侧文本。
 * @param color 文本颜色。
 * @param iconSize 图标边长。
 * @param iconCorner 图标圆角。
 * @param textFontSize 文本字号。
 * @param picMap 图片键值表；为空时不渲染图标。
 * @param modifier 施加于行的修饰符。
 */
@Composable
fun IslandImageTextRow(
    iconKey: String?,
    text: String,
    color: Color,
    iconSize: Dp,
    iconCorner: Dp,
    textFontSize: TextUnit,
    picMap: Map<String, String>?,
    modifier: Modifier = Modifier,
) {
    val url = iconKey?.let { resolveIconUrl(picMap, it) }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        IslandIcon(url = url, size = iconSize, corner = iconCorner)
        if (!url.isNullOrEmpty()) Spacer(modifier = Modifier.width(IslandGap.Inline))
        IslandText(text = text, color = color, fontSize = textFontSize)
    }
}
