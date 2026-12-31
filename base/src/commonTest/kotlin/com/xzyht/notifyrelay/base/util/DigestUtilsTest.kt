package com.xzyht.notifyrelay.base.util

import com.xzyht.notifyrelay.base.util.text.sha256
import com.xzyht.notifyrelay.base.util.text.toHex
import kotlin.test.Test
import kotlin.test.assertEquals

/** 摘要与十六进制编码的固定输出。 */
class DigestUtilsTest {
    @Test
    fun encodesLowercaseHexWithLeadingZero() {
        assertEquals("0001ff", byteArrayOf(0, 1, (-1).toByte()).toHex())
        assertEquals("", ByteArray(0).toHex())
    }

    @Test
    fun hashesKnownUtf8Vectors() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", sha256("abc"))
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", sha256(""))
        assertEquals("a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3", sha256("123"))
    }
}
