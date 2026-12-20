package com.xzyht.notifyrelay.ui.devtools

import org.json.JSONArray
import org.json.JSONObject

/**
 * 通知字段树的文本渲染器。
 *
 * 字符串值本身是 JSON 对象时展开为嵌套块；已截断的树在开头输出警告与截断位置清单。
 */
internal object NotificationFieldDumpText {
    private const val INDENT = "  "

    /** 把字段树渲染为可读文本；已截断时开头输出警告与截断位置清单。 */
    fun renderDumpText(root: JSONObject): String =
        buildString {
            if (root.optBoolean("truncated", false)) {
                appendLine("!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!")
                appendLine("!! 本次转储被截断，以下内容不完整，请勿当作全量数据 !!")
                appendLine("!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!")
                root
                    .optString("truncationSummary")
                    .takeIf { it.isNotBlank() }
                    ?.let { appendLine(it) }
                root.optJSONArray("truncations")?.let { array ->
                    for (i in 0 until array.length()) {
                        val event = array.optJSONObject(i) ?: continue
                        appendLine("  - ${event.optString("path")}: ${event.optString("reason")} (${event.optString("detail")})")
                    }
                }
                root
                    .optInt("truncationsOmitted", 0)
                    .takeIf { it > 0 }
                    ?.let { appendLine("  ...另有 $it 处截断未逐条列出") }
                appendLine("--------------------------------------------")
            }
            appendJsonBlock(this, root, 0)
        }.trimEnd()

    // ==================== 文本渲染 ====================

    private fun appendJsonBlock(
        builder: StringBuilder,
        json: JSONObject,
        depth: Int,
    ) {
        for (key in json.keys()) {
            appendValue(builder, key, json.opt(key), depth)
        }
    }

    private fun appendValue(
        builder: StringBuilder,
        label: String,
        value: Any?,
        depth: Int,
    ) {
        val indent = INDENT.repeat(depth)
        when (value) {
            null, JSONObject.NULL -> builder.append(indent).append(label).append(": null\n")
            is JSONObject -> {
                builder.append(indent).append(label).append(":\n")
                appendJsonBlock(builder, value, depth + 1)
            }
            is JSONArray -> {
                builder.append(indent).append(label).append(":\n")
                for (index in 0 until value.length()) {
                    appendValue(builder, "[$index]", value.opt(index), depth + 1)
                }
            }
            is String -> {
                val nested = parseNestedJson(value)
                if (nested != null) {
                    builder.append(indent).append(label).append(": (JSON)\n")
                    appendJsonBlock(builder, nested, depth + 1)
                } else {
                    builder
                        .append(indent)
                        .append(label)
                        .append(": ")
                        .append(value)
                        .append('\n')
                }
            }
            else ->
                builder
                    .append(indent)
                    .append(label)
                    .append(": ")
                    .append(value.toString())
                    .append('\n')
        }
    }

    /**
     * 字符串值本身是 JSON（如 `miui.focus.param`）时解析为对象，供文本渲染展开为嵌套块；
     * 不是 JSON 时返回 null，按普通字符串输出。
     */
    private fun parseNestedJson(text: String): JSONObject? {
        val trimmed = text.trim()
        if (trimmed.length < 2 || trimmed.first() != '{' || trimmed.last() != '}') return null
        return try {
            JSONObject(trimmed)
        } catch (_: Exception) {
            null
        }
    }
}
