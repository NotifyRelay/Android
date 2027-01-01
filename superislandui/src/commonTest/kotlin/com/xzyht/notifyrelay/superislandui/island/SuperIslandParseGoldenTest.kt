package com.xzyht.notifyrelay.superislandui.island

import com.xzyht.notifyrelay.superislandui.island.model.core.parseParamV2
import com.xzyht.notifyrelay.superislandui.island.model.extractIslandSummary
import com.xzyht.notifyrelay.superislandui.island.parse.AImageText1
import com.xzyht.notifyrelay.superislandui.island.parse.AImageText5
import com.xzyht.notifyrelay.superislandui.island.parse.BEmpty
import com.xzyht.notifyrelay.superislandui.island.parse.BFixedWidthDigitInfo
import com.xzyht.notifyrelay.superislandui.island.parse.BImageText2
import com.xzyht.notifyrelay.superislandui.island.parse.BImageText3
import com.xzyht.notifyrelay.superislandui.island.parse.BImageText6
import com.xzyht.notifyrelay.superislandui.island.parse.BProgressTextInfo
import com.xzyht.notifyrelay.superislandui.island.parse.BSameWidthDigitInfo
import com.xzyht.notifyrelay.superislandui.island.parse.BTextInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * 超级岛解析黄金测试：冻结迁移 kotlinx-serialization 前的字段语义与历史容错行为。
 */
class SuperIslandParseGoldenTest {
    private val fullJson =
        """
        {
          "protocol": "2",
          "business": "demo",
          "islandFirstFloat": "TRUE",
          "enableFloat": "TRUE",
          "updatable": "false",
          "timeout": 5.9,
          "sequence": "12.7",
          "reopen": "close",
          "cancel": "false",
          "aodPic": "aod",
          "aodTitle": 123,
          "ticker": "tick",
          "tickerPic": " ",
          "orderId": null,
          "extraInfo": {"carType": "SUV", "carColor": " red "},
          "baseInfo": {
            "type": "2",
            "title": 123,
            "subTitle": true,
            "content": null,
            "showDivider": "true",
            "showContentDivider": 1
          },
          "chatInfo": {
            "title": "chat",
            "timerInfo": {"timerType": "3", "timerWhen": "1000", "timerTotal": 2000, "timerSystemCurrent": 1500}
          },
          "highlightInfo": {
            "title": "hi",
            "type": -1,
            "picFunction": "pic_fn",
            "colorTitle": "FFFFFF",
            "iconOnly": "true"
          },
          "animTextInfo": {
            "animIconInfo": {"type": "2", "src": "anim_src"},
            "title": "anim",
            "timerInfo": {"timerType": 1}
          },
          "picInfo": {"type": "3", "pic": "pic_a", "actionInfo": {"actionTitle": "go", "actionIntentType": -1}},
          "progressInfo": {"progress": "60.9", "colorProgress": "00FF00", "isCCW": "true"},
          "multiProgressInfo": {"title": 5, "progress": "50", "picMiddleUnselected": "", "picMiddelUnselected": "alt"},
          "actions": [
            {"actionTitle": "确认", "actionIntentType": "2", "clickWithCollapse": "true"},
            "bad",
            {"actionTitle": "", "type": "1"}
          ],
          "hintInfo": {"type": 2, "title": "hint", "actionInfo": {"action": "act"}},
          "textButton": [{"actionTitle": "tb1"}],
          "iconTextInfo": {"animIconInfo": {"type": 1, "src": "icon_src"}, "title": "icon", "colorTitle": "AABBCC"},
          "highlightInfoV3": {"primaryText": "4899", "showSecondaryLine": true, "actionInfo": {"actionTitle": "pay"}},
          "bgInfo": {"type": "2", "picBg": "bg"},
          "param_island": {
            "smallIslandArea": {
              "title": "small",
              "content": "small_content",
              "combinePicInfo": {
                "picInfo": {"pic": "combine_pic"},
                "smallPicInfo": {"pic": "small_pic"},
                "progressInfo": {"progress": 30}
              }
            },
            "bigIslandArea": {
              "title": "big",
              "content": "big_content",
              "imageTextInfoLeft": {
                "type": "1",
                "textInfo": {"title": "L", "content": "LC", "narrowFont": "true", "showHighlightColor": 0},
                "picInfo": {"pic": "left_pic"}
              },
              "imageTextInfoRight": {
                "type": "2",
                "textInfo": {"title": "R", "content": "RC", "frontTitle": "RF"},
                "picInfo": {"type": "1", "pic": "right_pic"}
              }
            },
            "islandProperty": "1",
            "islandTimeout": "10",
            "dismissIsland": "true",
            "islandOrder": "false",
            "highlightColor": "FF0000",
            "shareData": {"pic": "sp", "title": "st", "content": "sc", "shareContent": "ss"}
          }
        }
        """.trimIndent()

    @Test
    fun parsesFullPayloadWithHistoricalCoercion() {
        val pv = assertNotNull(parseParamV2(fullJson))
        assertEquals("demo", pv.business)
        assertEquals(2, pv.protocol)
        assertEquals(true, pv.islandFirstFloat)
        assertEquals(true, pv.enableFloat)
        assertEquals(false, pv.updatable)
        assertEquals(5, pv.timeout)
        assertEquals(12L, pv.sequence)
        assertEquals("close", pv.reopen)
        assertEquals(false, pv.cancel)
        assertEquals("aod", pv.aodPic)
        assertEquals("123", pv.aodTitle)
        assertEquals("tick", pv.ticker)
        assertNull(pv.tickerPic)
        assertEquals("null", pv.orderId)
        assertEquals("SUV", pv.carType)
        assertEquals(" red ", pv.carColor)

        val base = assertNotNull(pv.baseInfo)
        assertEquals(2, base.type)
        assertEquals("123", base.title)
        assertEquals("true", base.subTitle)
        assertEquals("null", base.content)
        assertEquals(true, base.showDivider)
        assertEquals(false, base.showContentDivider)

        val chat = assertNotNull(pv.chatInfo)
        assertEquals("chat", chat.title)
        assertEquals(3, chat.timerInfo?.timerType)
        assertEquals(1000L, chat.timerInfo?.timerWhen)
        assertEquals(2000L, chat.timerInfo?.timerTotal)
        assertEquals(1500L, chat.timerInfo?.timerSystemCurrent)

        val highlight = assertNotNull(pv.highlightInfo)
        assertEquals("hi", highlight.title)
        assertNull(highlight.type)
        assertEquals("pic_fn", highlight.picFunction)
        assertEquals("FFFFFF", highlight.colors.title)
        assertEquals(true, highlight.iconOnly)

        val anim = assertNotNull(pv.animTextInfo)
        assertEquals(2, anim.icon.type)
        assertEquals("anim_src", anim.icon.src)
        assertEquals("anim", anim.title)
        assertEquals(1, anim.timerInfo?.timerType)

        val pic = assertNotNull(pv.picInfo)
        assertEquals(3, pic.type)
        assertEquals("pic_a", pic.pic)
        assertEquals("go", pic.actionInfo?.actionTitle)
        assertNull(pic.actionInfo?.actionIntentType)

        val progress = assertNotNull(pv.progressInfo)
        assertEquals(60, progress.progress)
        assertEquals("00FF00", progress.colorProgress)
        assertEquals(true, progress.isCCW)
        assertEquals(false, progress.isAutoProgress)

        val multi = assertNotNull(pv.multiProgressInfo)
        assertEquals("5", multi.title)
        assertEquals(50, multi.progress)
        assertEquals("alt", multi.picMiddleUnselected)

        assertEquals(2, pv.actions?.size)
        assertEquals("确认", pv.actions?.get(0)?.actionTitle)
        assertEquals(2, pv.actions?.get(0)?.actionIntentType)
        assertEquals(true, pv.actions?.get(0)?.clickWithCollapse)
        assertNull(pv.actions?.get(1)?.actionTitle)
        assertEquals(1, pv.actions?.get(1)?.type)

        val hint = assertNotNull(pv.hintInfo)
        assertEquals(2, hint.type)
        assertEquals("hint", hint.title)
        assertEquals("act", hint.actionInfo?.action)

        assertEquals(listOf("tb1"), pv.textButton?.actions?.map { it.actionTitle })

        val iconText = assertNotNull(pv.iconTextInfo)
        assertEquals(1, iconText.animIconInfo?.type)
        assertEquals("icon_src", iconText.animIconInfo?.src)
        assertEquals("icon", iconText.title)
        assertEquals("AABBCC", iconText.colors.title)

        val v3 = assertNotNull(pv.highlightInfoV3)
        assertEquals("4899", v3.primaryText)
        assertEquals(true, v3.showSecondaryLine)
        assertEquals("pay", v3.actionInfo?.actionTitle)

        val bg = assertNotNull(pv.bgInfo)
        assertEquals(2, bg.type)
        assertEquals("bg", bg.picBg)

        val island = assertNotNull(pv.paramIsland)
        assertEquals("FF0000", island.highlightColor)
        assertEquals(1, island.islandProperty)
        assertEquals(10, island.islandTimeout)
        assertEquals(true, island.dismissIsland)
        assertEquals(false, island.islandOrder)
        assertEquals("sp", island.shareData?.pic)
        assertEquals("ss", island.shareData?.shareContent)

        val small = assertNotNull(island.smallIslandArea)
        assertEquals("small", small.primaryText)
        assertEquals("small_content", small.secondaryText)
        assertEquals("combine_pic", small.iconKey)
        assertEquals("small_pic", small.smallIconKey)
        assertEquals(30, small.progressInfo?.progress)

        val big = assertNotNull(island.bigIslandArea)
        assertEquals("big", big.primaryText)
        assertEquals("big_content", big.secondaryText)
        assertEquals("left_pic", big.leftImage)
        assertEquals("right_pic", big.rightImage)
        assertEquals(false, big.isVerificationCode)
        val a = big.aComponent
        assertEquals(AImageText1(title = "L", content = "LC", narrowFont = true, showHighlightColor = false, picKey = "left_pic"), a)
        val b = big.bComponent
        assertEquals(
            BImageText2(frontTitle = "RF", title = "R", content = "RC", narrowFont = false, showHighlightColor = false, picKey = "right_pic"),
            b,
        )
    }

    @Test
    fun parsesFallbacksAndBranches() {
        val pv =
            assertNotNull(
                parseParamV2(
                    """
                    {
                      "iconTextInfo": {"title": "T", "subTitle": "S", "animIconInfo": {"src": "s1", "srcDark": "s2"}},
                      "param_island": {
                        "smallIsland": {"primaryText": "p"},
                        "bigIsland": {
                          "imageTextInfoLeft": {"type": 5, "textInfo": {"title": "A5"}, "picInfo": {"pic": "p5"}},
                          "imageTextInfoRight": {"type": 3, "textInfo": {"title": "B3"}, "picInfo": {"pic": "p3"}}
                        }
                      }
                    }
                    """.trimIndent(),
                ),
            )
        assertNotNull(pv.highlightInfo)
        assertEquals("T", pv.highlightInfo?.title)
        assertNotNull(pv.iconTextInfo)
        val big = assertNotNull(pv.paramIsland?.bigIslandArea)
        assertEquals(AImageText5(title = "A5", content = null, showHighlightColor = false, picKey = "p5"), big.aComponent)
        assertEquals(BImageText3(title = "B3", narrowFont = false, showHighlightColor = false, picKey = "p3"), big.bComponent)
        assertEquals("p", pv.paramIsland?.smallIslandArea?.primaryText)

        val cover =
            assertNotNull(
                parseParamV2(
                    """
                    {
                      "coverInfo": {"picCover": "cover", "title": "Cover", "content": "C", "subContent": "SC", "colorTitle": "111111"},
                      "textButton": {"actions": [{"actionTitle": "obj"}]}
                    }
                    """.trimIndent(),
                ),
            )
        assertEquals("cover", cover.iconTextInfo?.animIconInfo?.src)
        assertEquals("Cover", cover.iconTextInfo?.title)
        assertEquals("C", cover.iconTextInfo?.content)
        assertEquals("SC", cover.iconTextInfo?.subContent)
        assertEquals("111111", cover.iconTextInfo?.colors?.title)
        assertEquals(
            "obj",
            cover.textButton
                ?.actions
                ?.single()
                ?.actionTitle,
        )
    }

    @Test
    fun parsesBigIslandVariants() {
        val pv =
            assertNotNull(
                parseParamV2(
                    """
                    {
                      "param_island": {
                        "bigIslandArea": {
                          "imageTextInfoLeft": {"type": 1, "textInfo": {"title": "验证码", "showHighlightColor": true}},
                          "textInfo": {"title": "123456"},
                          "fixedWidthDigitInfo": {"digit": "08:30"},
                          "sameWidthDigitInfo": {"timer": {"timerType": 1, "timerWhen": 10}, "digit": "00:00"},
                          "progressTextInfo": {"textInfo": {"title": "进度"}, "progressInfo": {"progress": 40, "colorReach": "#FF0000"}, "picInfo": {"type": 1, "pic": "prog_pic"}}
                        }
                      }
                    }
                    """.trimIndent(),
                ),
            )
        val big = assertNotNull(pv.paramIsland?.bigIslandArea)
        assertEquals(true, big.isVerificationCode)
        assertEquals("123456", big.verificationCode)
        assertEquals(BTextInfo(title = "123456", frontTitle = null, content = null, narrowFont = false, showHighlightColor = false), big.bComponent)

        val pv2 =
            assertNotNull(
                parseParamV2(
                    """
                    {"param_island": {"bigIslandArea": {
                      "fixedWidthDigitInfo": {"digit": "08:30", "content": "c"},
                      "imageTextInfoLeft": {"type": 5, "textInfo": {"title": "A"}, "picInfo": {"pic": "p"}}
                    }}}
                    """.trimIndent(),
                ),
            )
        assertEquals(
            BFixedWidthDigitInfo(digit = "08:30", content = "c", showHighlightColor = false),
            pv2.paramIsland?.bigIslandArea?.bComponent,
        )

        val pv3 =
            assertNotNull(
                parseParamV2(
                    """
                    {"param_island": {"bigIslandArea": {
                      "imageTextInfoLeft": {"type": 5, "textInfo": {"title": "A"}, "picInfo": {"pic": "p"}},
                      "imageTextInfoRight": {"type": 2, "textInfo": {"title": "R"}, "picInfo": {"type": 1, "pic": "rp"}},
                      "sameWidthDigitInfo": {"timer": {"timerType": 1, "timerWhen": 10}, "digit": "00:00"},
                      "textInfo": {"title": "T"}
                    }}}
                    """.trimIndent(),
                ),
            )
        assertEquals(
            BImageText2(frontTitle = null, title = "R", content = null, narrowFont = false, showHighlightColor = false, picKey = "rp"),
            pv3.paramIsland?.bigIslandArea?.bComponent,
        )

        val pv4 =
            assertNotNull(
                parseParamV2(
                    """
                    {"param_island": {"bigIslandArea": {
                      "imageTextInfoLeft": {"type": 5, "textInfo": {"title": "A"}, "picInfo": {"pic": "p"}},
                      "imageTextInfoRight": {"type": 6, "textInfo": {"title": "88"}, "picInfo": {"pic": "rp"}},
                      "sameWidthDigitInfo": {"timer": {"timerType": 1, "timerWhen": 10}},
                      "picInfo": {"type": 1, "pic": "bp"}
                    }}}
                    """.trimIndent(),
                ),
            )
        assertEquals(
            BImageText6(title = "88", narrowFont = false, showHighlightColor = false, picKey = "rp"),
            pv4.paramIsland?.bigIslandArea?.bComponent,
        )

        val pv5 =
            assertNotNull(
                parseParamV2(
                    """
                    {"param_island": {"bigIslandArea": {
                      "imageTextInfoLeft": {"type": 5, "textInfo": {"title": "A"}, "picInfo": {"pic": "p"}},
                      "imageTextInfoRight": {"type": 4},
                      "progressTextInfo": {"textInfo": {"title": "进度"}, "progressInfo": {"progress": 40}, "picInfo": {"type": 1, "pic": "bp"}}
                    }}}
                    """.trimIndent(),
                ),
            )
        assertEquals(BEmpty, pv5.paramIsland?.bigIslandArea?.bComponent)

        val pv5b =
            assertNotNull(
                parseParamV2(
                    """
                    {"param_island": {"bigIslandArea": {
                      "imageTextInfoLeft": {"type": 5, "textInfo": {"title": "A"}, "picInfo": {"pic": "p"}},
                      "progressTextInfo": {"textInfo": {"title": "进度"}, "progressInfo": {"progress": 40}, "picInfo": {"type": 1, "pic": "bp"}}
                    }}}
                    """.trimIndent(),
                ),
            )
        assertEquals(
            BProgressTextInfo(title = "进度", progress = 40, colorReach = null, colorUnReach = null, isCCW = false, picKey = "bp"),
            pv5b.paramIsland?.bigIslandArea?.bComponent,
        )

        val pv6 =
            assertNotNull(
                parseParamV2(
                    """
                    {"param_island": {"bigIslandArea": {
                      "imageTextInfoLeft": {"type": 5, "textInfo": {"title": "A"}, "picInfo": {"pic": "p"}},
                      "imageTextInfoRight": {"type": 3, "textInfo": {"title": "R"}, "picInfo": {"pic": "rp"}},
                      "sameWidthDigitInfo": {"timer": {"timerType": 1, "timerWhen": 10}},
                      "picInfo": {"type": 1, "pic": "bp"}
                    }}}
                    """.trimIndent(),
                ),
            )
        assertEquals(
            BImageText3(title = "R", narrowFont = false, showHighlightColor = false, picKey = "rp"),
            pv6.paramIsland?.bigIslandArea?.bComponent,
        )
        assertEquals(BSameWidthDigitInfo(digit = null, timer = null, content = null, showHighlightColor = false).kind, "sameWidthDigitInfo")
        assertNull(
            pv6.paramIsland
                ?.bigIslandArea
                ?.bComponent
                ?.let { null },
        )
    }

    @Test
    fun parsesInvalidAndEmptyInputs() {
        assertNull(parseParamV2("not json"))
        assertNull(parseParamV2("null"))
        val pv = assertNotNull(parseParamV2("{}"))
        assertNull(pv.baseInfo)
        assertNull(pv.paramIsland)
        assertNull(pv.business)
        assertNull(pv.actions)
        val pv2 = assertNotNull(parseParamV2("""{"actions": [1, "x", null]}"""))
        assertEquals(0, pv2.actions?.size)
        val pv3 =
            assertNotNull(
                parseParamV2(
                    """{"param_island": {"bigIslandArea": {"imageTextInfoLeft": {"type": 1, "textInfo": {"title": "  ", "content": ""}}}}}""",
                ),
            )
        val big = assertNotNull(pv3.paramIsland?.bigIslandArea)
        assertEquals(AImageText1(title = null, content = null, picKey = null), big.aComponent)
        assertEquals(BEmpty, big.bComponent)
    }

    @Test
    fun summaryGolden() {
        val summary =
            extractIslandSummary(
                """
                {"param_v2": {"baseInfo": {"title": "T", "content": "C"}, "param_island": {"smallIslandArea": {"title": "S", "content": "SC"}, "bigIslandArea": {"textInfo": {"title": "B"}}}}}
                """.trimIndent(),
                null,
            )
        assertEquals("T", summary.title)
        assertEquals("C", summary.text)
        assertEquals("""{"smallIslandArea":{"title":"S","content":"SC"},"bigIslandArea":{"textInfo":{"title":"B"}}}""", summary.paramIslandRaw)
        assertEquals("""{"textInfo":{"title":"B"}}""", summary.bigIslandAreaRaw)
    }
}
