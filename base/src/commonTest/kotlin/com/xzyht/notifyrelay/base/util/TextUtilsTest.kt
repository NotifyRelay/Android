package com.xzyht.notifyrelay.base.util

import com.xzyht.notifyrelay.base.util.text.TextUtils
import kotlin.test.Test
import kotlin.test.assertEquals

/** unescapeHtml 的转义顺序与边界。 */
class TextUtilsTest {
    @Test
    fun unescapesUnicodeEscapesThenEntities() {
        assertEquals("<a href=\"x\">&</a>", TextUtils.unescapeHtml("\\u003ca href=\\u0022x\\u0022\\u003e&amp;\\u003c/a\\u003e"))
    }

    @Test
    fun supportsAllCommonEntities() {
        assertEquals("< > \" ' & <", TextUtils.unescapeHtml("&lt; &gt; &quot; &apos; &amp; \\u003c"))
    }

    @Test
    fun plainTextUnchanged() {
        assertEquals("普通文本", TextUtils.unescapeHtml("普通文本"))
    }

    @Test
    fun leavesNonUnicodeJavaEscapesUntouched() {
        assertEquals("a\\nb", TextUtils.unescapeHtml("a\\nb"))
        assertEquals("C:\\temp", TextUtils.unescapeHtml("C:\\temp"))
    }
}
