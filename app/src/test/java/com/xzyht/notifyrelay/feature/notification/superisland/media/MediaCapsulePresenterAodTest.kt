package com.xzyht.notifyrelay.feature.notification.superisland.media

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import notifyrelay.app.feature.notification.superisland.media.MediaCapsulePresenter
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaCapsulePresenterAodTest {
    @Test
    fun payloadCarriesAodTitleAndCoverBackedAodPic() {
        val payload = MediaCapsulePresenter.buildParamV2("晴天", "周杰伦", "晴天", "周杰伦")

        val paramV2 = Json.parseToJsonElement(payload).jsonObject
        assertEquals("晴天", paramV2["aodTitle"]?.jsonPrimitive?.content)
        // 息屏图标复用封面资源：aodPic 必须是 pics Bundle 中已有的 key
        assertEquals(MediaCapsulePresenter.PIC_COVER, paramV2["aodPic"]?.jsonPrimitive?.content)
    }
}
