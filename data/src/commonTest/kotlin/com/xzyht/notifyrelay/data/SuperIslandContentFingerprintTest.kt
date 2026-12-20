package com.xzyht.notifyrelay.data

import com.xzyht.notifyrelay.data.database.history.SuperIslandContentFingerprint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * 超级岛历史的事件身份判定。
 *
 * 历史记录「发生过什么」：同一次活动里进度推进、计时误差校准不产生新事件，
 * 但标题、正文、特征 ID 或计时起点变化必须另起一条。
 * 参数结构取自超级岛模板库的进度与计时组件。
 */
class SuperIslandContentFingerprintTest {
    @Test
    fun progressAdvanceKeepsSameEvent() {
        val first = alarm(progress = 40)
        val second = alarm(progress = 60)

        assertEquals(
            SuperIslandContentFingerprint.of(DEVICE, PKG, PKG, FEATURE, TITLE, TEXT, first),
            SuperIslandContentFingerprint.of(DEVICE, PKG, PKG, FEATURE, TITLE, TEXT, second),
        )
    }

    @Test
    fun timerErrorCalibrationKeepsSameEvent() {
        val first = timer(timerSystemCurrent = 1_700_000_000_000L)
        val second = timer(timerSystemCurrent = 1_700_000_123_456L)

        assertEquals(
            SuperIslandContentFingerprint.of(DEVICE, PKG, PKG, FEATURE, TITLE, TEXT, first),
            SuperIslandContentFingerprint.of(DEVICE, PKG, PKG, FEATURE, TITLE, TEXT, second),
        )
    }

    @Test
    fun timerStartChangeIsDifferentEvent() {
        val first = timer(timerWhen = 1_700_000_000_000L)
        val second = timer(timerWhen = 1_700_000_600_000L)

        assertNotEquals(
            SuperIslandContentFingerprint.of(DEVICE, PKG, PKG, FEATURE, TITLE, TEXT, first),
            SuperIslandContentFingerprint.of(DEVICE, PKG, PKG, FEATURE, TITLE, TEXT, second),
        )
    }

    @Test
    fun textChangeIsDifferentEvent() {
        val body = alarm(progress = 40)

        assertNotEquals(
            SuperIslandContentFingerprint.of(DEVICE, PKG, PKG, FEATURE, TITLE, "蓝色预警", body),
            SuperIslandContentFingerprint.of(DEVICE, PKG, PKG, FEATURE, TITLE, "橙色预警", body),
        )
    }

    @Test
    fun unparsableParamsFallBackToRawText() {
        val raw = "{not json"

        // 解析失败时原文参与指纹：可解析与不可解析必须得到不同结果，避免误合并
        assertEquals(raw, SuperIslandContentFingerprint.normalize(raw))
        assertNotEquals(
            SuperIslandContentFingerprint.of(DEVICE, PKG, PKG, FEATURE, TITLE, TEXT, raw),
            SuperIslandContentFingerprint.of(DEVICE, PKG, PKG, FEATURE, TITLE, TEXT, "{}"),
        )
    }

    @Test
    fun nestedIslandProgressIsNormalized() {
        val first = nested(progress = 10)
        val second = nested(progress = 90)

        // 岛分区内的进度按后缀匹配，任意嵌套深度都命中
        assertEquals(
            SuperIslandContentFingerprint.of(DEVICE, PKG, PKG, FEATURE, TITLE, TEXT, first),
            SuperIslandContentFingerprint.of(DEVICE, PKG, PKG, FEATURE, TITLE, TEXT, second),
        )
    }

    private fun alarm(progress: Int): String =
        """
        {"business":"demo_progress","progressInfo":{"progress":$progress,"colorProgress":"#FF8514"}}
        """.trimIndent()

    private fun timer(
        timerWhen: Long = 1_700_000_000_000L,
        timerSystemCurrent: Long = 1_700_000_000_000L,
    ): String =
        """
        {"business":"demo_multi_progress","baseInfo":{"title":"排水"},
         "timerInfo":{"timerType":-1,"timerWhen":$timerWhen,"timerTotal":3600000,"timerSystemCurrent":$timerSystemCurrent}}
        """.trimIndent()

    private fun nested(progress: Int): String =
        """
        {"param_island":{"bigIslandArea":{"multiProgressInfo":{"progress":$progress,"points":3}}}}
        """.trimIndent()

    private companion object {
        const val DEVICE = "device-uuid"
        const val PKG = "com.miui.weather2"
        const val FEATURE = "0|com.miui.weather2|1164505102|null|10266"
        const val TITLE = "暴雨蓝色预警"
        const val TEXT = "汉江"
    }
}
