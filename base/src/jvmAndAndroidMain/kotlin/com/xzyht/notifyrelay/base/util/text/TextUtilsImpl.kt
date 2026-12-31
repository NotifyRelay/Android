package com.xzyht.notifyrelay.base.util.text

import org.apache.commons.lang3.StringEscapeUtils

@Suppress("DEPRECATION")
actual fun unescapeHtmlImpl(input: String): String = StringEscapeUtils.unescapeHtml4(unescapeUnicodeEscapes(input).replace("&apos;", "'"))

/** 只还原 `\\uXXXX` 形式的转义序列，其余字符与转义保持原样。 */
@Suppress("DEPRECATION")
private fun unescapeUnicodeEscapes(input: String): String {
    val regex = Regex("\\\\u([0-9a-fA-F]{4})")
    return regex.replace(input) { match ->
        match.groupValues[1]
            .toInt(16)
            .toChar()
            .toString()
    }
}
