package com.xzyht.notifyrelay.desktop.platform

import com.xzyht.notifyrelay.desktop.platform.clipboard.Win32Clipboard
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * 剪贴板换行归一。
 *
 * 平台把内容交给 Rust 前、以及写回系统剪贴板前统一为 `LF`；Rust 的防循环以内容相等为前提，
 * 该归一必须幂等，才能让回读值与接收登记值逐字相等。
 */
class ClipboardNewlineNormalizationTest {
    @Test
    fun crlfCollapsesToLf() {
        assertEquals("a\nb", Win32Clipboard.normalizeNewlines("a\r\nb"))
    }

    @Test
    fun loneCrTabAndAstralCharactersSurvive() {
        assertEquals("a\rb\tc 𝄞", Win32Clipboard.normalizeNewlines("a\rb\tc 𝄞"))
    }

    @Test
    fun normalizationIsIdempotent() {
        val samples = listOf("a\r\nb", "a\nb", "a\rb", "C:\\Users\\a\r\nb\r\n")
        for (sample in samples) {
            val once = Win32Clipboard.normalizeNewlines(sample)
            assertEquals(once, Win32Clipboard.normalizeNewlines(once))
        }
    }
}
