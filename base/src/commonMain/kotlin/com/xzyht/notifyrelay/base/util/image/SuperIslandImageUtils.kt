package com.xzyht.notifyrelay.base.util.image

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.nodes.Element
import com.fleeksoft.ksoup.nodes.Node
import com.fleeksoft.ksoup.nodes.TextNode
import com.xzyht.notifyrelay.base.util.image.SuperIslandImageUtils.FOCUS_PIC_PREFIX
import com.xzyht.notifyrelay.base.util.text.ColorUtils
import com.xzyht.notifyrelay.base.util.text.TextUtils

/**
 * 超级岛图片与文本工具（纯函数）。
 *
 * 备选图标 URL 解析与简易 HTML 文本解析只使用公共 API，
 * 故置于 `:base` 供 `:shared` 与 `:superislandui` 共用；图片加载依赖平台解码能力，不在本类。
 */
object SuperIslandImageUtils {
    /** 备选图标键前缀，取自超级岛协议中 focus 图标的键名约定。 */
    private const val FOCUS_PIC_PREFIX = "miui.focus.pic_"

    /** color 属性解析失败时使用的默认颜色。 */
    private const val DEFAULT_TEXT_COLOR = -1

    /**
     * 解析备选图标 URL：取 [picMap] 中前缀为 [FOCUS_PIC_PREFIX] 的第二个键对应的值。
     *
     * @param picMap 图标键值表，可为 null。
     * @return 备选图标 URL；无第二个可选键时返回 null。
     */
    fun resolveFallbackIconUrl(picMap: Map<String, String>?): String? {
        if (picMap == null) return null
        val secondKey =
            picMap.keys
                .filter { it.startsWith(FOCUS_PIC_PREFIX) }
                .toList()
                .getOrNull(1)
                ?: return null
        return picMap[secondKey]
    }

    /**
     * 解析简单 HTML 标签，转换为 [AnnotatedString]。
     *
     * 仅处理 font 标签的 color 属性，其余标签按文本原文处理。
     *
     * @param html 原始带标签文本。
     * @return 带样式文本。
     */
    fun parseSimpleHtmlToAnnotatedString(html: String): AnnotatedString {
        val builder = AnnotatedString.Builder()
        val document = Ksoup.parseBodyFragment(TextUtils.unescapeUnicodeEscapes(html))
        appendNode(builder, document.body())
        return builder.toAnnotatedString()
    }

    private fun appendNode(
        builder: AnnotatedString.Builder,
        node: Node,
    ) {
        when (node) {
            is TextNode -> builder.append(node.text())
            is Element -> {
                if (node.normalName().equals("font", ignoreCase = true)) {
                    val colorInt = ColorUtils.parseColor(node.attr("color")) ?: DEFAULT_TEXT_COLOR
                    val pushed = colorInt != DEFAULT_TEXT_COLOR
                    if (pushed) builder.pushStyle(SpanStyle(color = Color(colorInt)))
                    node.childNodes().forEach { appendNode(builder, it) }
                    if (pushed) builder.pop()
                } else {
                    node.childNodes().forEach { appendNode(builder, it) }
                }
            }
            else -> builder.append(node.outerHtml())
        }
    }
}
