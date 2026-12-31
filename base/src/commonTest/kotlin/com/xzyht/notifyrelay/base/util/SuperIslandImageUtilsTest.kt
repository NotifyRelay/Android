package com.xzyht.notifyrelay.base.util

import androidx.compose.ui.graphics.Color
import com.xzyht.notifyrelay.base.util.image.SuperIslandImageUtils
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** parseSimpleHtmlToAnnotatedString 的 font 着色与实体还原。 */
class SuperIslandImageUtilsTest {
    @Test
    fun plainTextHasNoSpanStyles() {
        val result = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString("普通文本")
        assertEquals("普通文本", result.text)
        assertTrue(result.spanStyles.isEmpty())
    }

    @Test
    fun fontColorAppliesSpanStyle() {
        val result = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString("<font color=\"#FF0000\">红字</font>")
        assertEquals("红字", result.text)
        assertEquals(1, result.spanStyles.size)
        assertEquals(
            Color(0xFFFF0000),
            result.spanStyles
                .first()
                .item.color,
        )
        assertEquals(0, result.spanStyles.first().start)
        assertEquals(2, result.spanStyles.first().end)
    }

    @Test
    fun nestedFontColorsStack() {
        val result = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString("<font color='#FF0000'>a<font color=#0000FF>b</font>c</font>")
        assertEquals("abc", result.text)
        assertEquals(2, result.spanStyles.size)
    }

    @Test
    fun unclosedFontStillStylesText() {
        val result = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString("<font color=\"#00FF00\">绿色")
        assertEquals("绿色", result.text)
        assertEquals(1, result.spanStyles.size)
    }

    @Test
    fun entitiesAndUnicodeEscapesAreRestored() {
        val result = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString("\\u003cspan\\u003e &amp; &lt;b&gt;")
        assertEquals(" & <b>", result.text)
    }

    @Test
    fun nonFontTagsAreDroppedButTextKept() {
        val result = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString("<b>粗</b><i>斜</i>")
        assertEquals("粗斜", result.text)
        assertTrue(result.spanStyles.isEmpty())
    }

    @Test
    fun invalidFontColorIsIgnored() {
        val result = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString("<font color=\"red\">文本</font>")
        assertEquals("文本", result.text)
        assertFalse(result.spanStyles.isNotEmpty())
    }
}
