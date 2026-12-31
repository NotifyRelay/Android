package com.xzyht.notifyrelay.base.util.text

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
    fun unescapeHtml(input: String): String = unescapeHtmlImpl(input)
}

/** 平台实现：先反转义 Java 风格 `\\uXXXX` 序列，再还原 HTML 4 实体。 */
expect fun unescapeHtmlImpl(input: String): String
