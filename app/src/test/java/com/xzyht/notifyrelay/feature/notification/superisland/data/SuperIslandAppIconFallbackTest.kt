package com.xzyht.notifyrelay.feature.notification.superisland.data

import com.xzyht.notifyrelay.feature.notification.superisland.formatter.SuperIslandAppIconFallback
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SuperIslandAppIconFallbackTest {
    private val appIconMap = mapOf(SuperIslandAppIconFallback.PIC_APP_ICON to "data:image/png;base64,AAA")

    private fun paramV2(json: String): JsonObject = Json.parseToJsonElement(json).jsonObject["param_v2"]!!.jsonObject

    @Test
    fun fillsAodAndTickerPicsWhenAbsent() {
        val raw = """{"param_v2":{"business":"taxi","param_island":{"bigIslandArea":{},"smallIslandArea":{}}}}"""

        val patched = SuperIslandAppIconFallback.apply(raw, appIconMap)!!

        val paramV2 = paramV2(patched)
        assertEquals(SuperIslandAppIconFallback.PIC_APP_ICON, paramV2["aodPic"]?.jsonPrimitive?.content)
        assertEquals(SuperIslandAppIconFallback.PIC_APP_ICON, paramV2["tickerPic"]?.jsonPrimitive?.content)
        assertEquals(SuperIslandAppIconFallback.PIC_APP_ICON, paramV2["tickerPicDark"]?.jsonPrimitive?.content)
    }

    @Test
    fun keepsConfiguredPics() {
        val raw = """{"param_v2":{"business":"taxi","aodPic":"miui.focus.pic_aod","tickerPic":"miui.focus.pic_ticker","tickerPicDark":"miui.focus.pic_ticker_dark","param_island":{"bigIslandArea":{},"smallIslandArea":{}}}}"""

        val patched = SuperIslandAppIconFallback.apply(raw, appIconMap)!!

        val paramV2 = paramV2(patched)
        assertEquals("miui.focus.pic_aod", paramV2["aodPic"]?.jsonPrimitive?.content)
        assertEquals("miui.focus.pic_ticker", paramV2["tickerPic"]?.jsonPrimitive?.content)
        assertEquals("miui.focus.pic_ticker_dark", paramV2["tickerPicDark"]?.jsonPrimitive?.content)
    }

    @Test
    fun fillsAppIconPicInfoOfBigIslandLeftAndSmallIsland() {
        val raw =
            """{"param_v2":{"business":"taxi","param_island":{"bigIslandArea":{"imageTextInfoLeft":{"type":1,"picInfo":{"type":1}}},"smallIslandArea":{"picInfo":{"type":1}}}}}"""

        val patched = SuperIslandAppIconFallback.apply(raw, appIconMap)!!

        val island = paramV2(patched)["param_island"]!!.jsonObject
        val left = island["bigIslandArea"]!!.jsonObject["imageTextInfoLeft"]!!.jsonObject
        assertEquals(SuperIslandAppIconFallback.PIC_APP_ICON, left["picInfo"]!!.jsonObject["pic"]?.jsonPrimitive?.content)
        val small = island["smallIslandArea"]!!.jsonObject
        assertEquals(SuperIslandAppIconFallback.PIC_APP_ICON, small["picInfo"]!!.jsonObject["pic"]?.jsonPrimitive?.content)
    }

    @Test
    fun leavesTextOnlySmallIslandUntouched() {
        val raw =
            """{"param_v2":{"business":"taxi","param_island":{"bigIslandArea":{},"smallIslandArea":{"textInfo":{"title":"24%"}}}}}"""

        val patched = SuperIslandAppIconFallback.apply(raw, appIconMap)!!

        val small = paramV2(patched)["param_island"]!!.jsonObject["smallIslandArea"]!!.jsonObject
        assertFalse("纯文本小岛不应补出 picInfo", small.containsKey("picInfo"))
        assertTrue(small.containsKey("textInfo"))
    }

    @Test
    fun leavesNonAppIconPicInfoUntouched() {
        val raw =
            """{"param_v2":{"business":"taxi","param_island":{"bigIslandArea":{},"smallIslandArea":{"picInfo":{"type":3}}}}}"""

        val patched = SuperIslandAppIconFallback.apply(raw, appIconMap)!!

        val small = paramV2(patched)["param_island"]!!.jsonObject["smallIslandArea"]!!.jsonObject
        assertFalse("非 appIcon 类型不应补 pic", small["picInfo"]!!.jsonObject.containsKey("pic"))
    }

    @Test
    fun returnsOriginalWhenAppIconMissing() {
        val raw = """{"param_v2":{"business":"taxi","param_island":{"bigIslandArea":{},"smallIslandArea":{}}}}"""

        assertSame(raw, SuperIslandAppIconFallback.apply(raw, emptyMap()))
        assertSame(raw, SuperIslandAppIconFallback.apply(raw, mapOf(SuperIslandAppIconFallback.PIC_APP_ICON to " ")))
        assertSame(raw, SuperIslandAppIconFallback.apply(raw, null))
    }

    @Test
    fun returnsOriginalWhenNothingToFill() {
        val raw =
            """{"param_v2":{"business":"taxi","aodPic":"miui.focus.pic_aod","tickerPic":"miui.focus.pic_ticker","tickerPicDark":"miui.focus.pic_ticker_dark","param_island":{"bigIslandArea":{},"smallIslandArea":{"textInfo":{"title":"24%"}}}}}"""

        assertSame(raw, SuperIslandAppIconFallback.apply(raw, appIconMap))
    }

    @Test
    fun returnsOriginalWhenParamUnparsable() {
        val raw = "not-json"

        assertSame(raw, SuperIslandAppIconFallback.apply(raw, appIconMap))
    }

    @Test
    fun keepsExistingKeyOrderAndAppendsFilledOnes() {
        val raw = """{"param_v2":{"business":"taxi","protocol":1,"param_island":{"bigIslandArea":{},"smallIslandArea":{}}}}"""

        val patched = SuperIslandAppIconFallback.apply(raw, appIconMap)!!

        // 已有键保持原位置，补入的键追加在 param_v2 末尾
        assertTrue(patched.indexOf("\"business\"") < patched.indexOf("\"protocol\""))
        assertTrue(patched.indexOf("\"protocol\"") < patched.indexOf("\"aodPic\""))
        assertEquals("""{"param_v2":{"business":"taxi","protocol":1,"param_island":{"bigIslandArea":{},"smallIslandArea":{}},"aodPic":"miui.focus.pic_app_icon","tickerPic":"miui.focus.pic_app_icon","tickerPicDark":"miui.focus.pic_app_icon"}}""", patched)
    }
}
