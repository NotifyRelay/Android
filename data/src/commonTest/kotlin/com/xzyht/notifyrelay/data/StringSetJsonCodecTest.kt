package com.xzyht.notifyrelay.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/** StringSetJsonCodec 的 JSON 兼容性。 */
class StringSetJsonCodecTest {
    @Test
    fun decodesLegacyGsonEscapedHtml() {
        assertEquals(setOf("<tag>&=", "'quote'"), StringSetJsonCodec.decode("[\"\\u003ctag\\u003e\\u0026\\u003d\",\"\\u0027quote\\u0027\"]"))
    }

    @Test
    fun roundTripsSpecialCharacters() {
        val values = linkedSetOf("a", "\"b\"", "line\nbreak", "中文", "", "slash\\path")
        assertEquals(values, StringSetJsonCodec.decode(StringSetJsonCodec.encode(values)))
    }

    @Test
    fun returnsNullForEmptyOrNullLiteral() {
        assertNull(StringSetJsonCodec.decode(""))
        assertNull(StringSetJsonCodec.decode("   "))
        assertNull(StringSetJsonCodec.decode("null"))
    }

    @Test
    fun rejectsMalformedJson() {
        assertFailsWith<IllegalArgumentException> { StringSetJsonCodec.decode("[\"a\",]") }
        assertFailsWith<IllegalArgumentException> { StringSetJsonCodec.decode("{\"a\":1}") }
        assertFailsWith<IllegalArgumentException> { StringSetJsonCodec.decode("[1]") }
    }
}
