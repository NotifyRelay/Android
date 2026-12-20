package com.xzyht.notifyrelay.superislandui.island.model.template

import com.xzyht.notifyrelay.base.util.text.ColorUtils
import com.xzyht.notifyrelay.superislandui.island.model.optNonEmptyString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive

/**
 * 模板组件的深浅两套文字配色。
 *
 * 厂商模板给每段文本都准备了浅色与深色两份字段（colorXxx / colorXxxDark）。
 * 封面、新图文与强调图文三个组件的配色字段完全同名，集中在 [parseTextColors] 解析。
 *
 * @param title 主要文本颜色
 * @param titleDark 深色模式主要文本颜色
 * @param content 次要文本颜色
 * @param contentDark 深色模式次要文本颜色
 * @param subContent 次要文本2颜色
 * @param subContentDark 深色模式次要文本2颜色
 */
data class TextColors(
    val title: String? = null,
    val titleDark: String? = null,
    val content: String? = null,
    val contentDark: String? = null,
    val subContent: String? = null,
    val subContentDark: String? = null,
)

/**
 * 把配色展开成厂商格式的扁平字段。
 *
 * 组件内部用 [TextColors] 合并保存，对外序列化时必须还原成 colorXxx / colorXxxDark，
 * 否则发出的载荷缺少厂商读取的字段。
 *
 * @param target 目标 JSON 构建器
 */
fun TextColors.putTo(target: JsonObjectBuilder) {
    if (title != null) target.put("colorTitle", JsonPrimitive(title))
    if (titleDark != null) target.put("colorTitleDark", JsonPrimitive(titleDark))
    if (content != null) target.put("colorContent", JsonPrimitive(content))
    if (contentDark != null) target.put("colorContentDark", JsonPrimitive(contentDark))
    if (subContent != null) target.put("colorSubContent", JsonPrimitive(subContent))
    if (subContentDark != null) target.put("colorSubContentDark", JsonPrimitive(subContentDark))
}

/**
 * 按主题取一段文本的颜色。
 *
 * 深色模式优先取 `*Dark`，未提供时退回浅色那一份；两份都没有时返回 [fallback]。
 *
 * @param light 浅色主题颜色文本
 * @param dark 深色主题颜色文本
 * @param preferDark 当前是否深色主题
 * @param fallback 两份都缺省时的 ARGB 兜底色
 */
fun pickTextColor(
    light: String?,
    dark: String?,
    preferDark: Boolean,
    fallback: Int,
): Int {
    val parsed = if (preferDark) ColorUtils.parseColor(dark) else ColorUtils.parseColor(light)
    return parsed
        ?: ColorUtils.parseColor(if (preferDark) light else dark)
        ?: fallback
}

/**
 * 解析 [TextColors]；字段缺省或为空串时按未提供处理。
 *
 * @param json 组件节点
 */
fun parseTextColors(json: JsonObject): TextColors =
    TextColors(
        title = json.optNonEmptyString("colorTitle"),
        titleDark = json.optNonEmptyString("colorTitleDark"),
        content = json.optNonEmptyString("colorContent"),
        contentDark = json.optNonEmptyString("colorContentDark"),
        subContent = json.optNonEmptyString("colorSubContent"),
        subContentDark = json.optNonEmptyString("colorSubContentDark"),
    )
