package com.xzyht.notifyrelay.base.util.text

import com.fleeksoft.ksoup.nodes.Entities

/**
 * 文本处理工具类。
 */
object TextUtils {
    /**
     * 还原 `\\uXXXX` 形式的转义序列与 HTML 实体。
     *
     * 处理顺序固定为转义序列在前、实体在后。
     *
     * @param input 原始文本。
     * @return 还原后的文本。
     */
    fun unescapeHtml(input: String): String = Entities.unescape(unescapeUnicodeEscapes(input))

    /** 只还原 `\\uXXXX` 形式的转义序列，其余字符与转义保持原样。 */
    internal fun unescapeUnicodeEscapes(input: String): String =
        UNICODE_ESCAPE.replace(input) { match ->
            match.groupValues[1]
                .toInt(16)
                .toChar()
                .toString()
        }

    private val UNICODE_ESCAPE = Regex("\\\\u([0-9a-fA-F]{4})")
}
