package com.xzyht.notifyrelay.feature.share

import notifyrelay.app.feature.share.ShareDecision
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 分流判定的单元测试：阈值边界与内容形态，不依赖 Android 框架类。 */
class ShareDecisionTest {
    @Test
    fun singleTextWithinThresholdUsesClipboard() {
        assertTrue(ShareDecision.useClipboard(text = "hello", uriCount = 0, mime = null, size = 0))
    }

    @Test
    fun textAtThresholdPlusOneUsesFile() {
        val bytes = ShareDecision.CLIPBOARD_THRESHOLD + 1
        assertFalse(ShareDecision.useClipboard(text = "a", uriCount = 0, mime = null, size = bytes))
    }

    @Test
    fun singleSmallImageUsesClipboard() {
        assertTrue(
            ShareDecision.useClipboard(
                text = null,
                uriCount = 1,
                mime = "image/png",
                size = ShareDecision.CLIPBOARD_THRESHOLD,
            ),
        )
    }

    @Test
    fun singleLargeImageUsesFile() {
        assertFalse(
            ShareDecision.useClipboard(
                text = null,
                uriCount = 1,
                mime = "image/png",
                size = ShareDecision.CLIPBOARD_THRESHOLD + 1,
            ),
        )
    }

    @Test
    fun multipleFilesUseFile() {
        assertFalse(ShareDecision.useClipboard(text = null, uriCount = 2, mime = "image/png", size = 10))
    }

    @Test
    fun nonImageFileUsesFile() {
        assertFalse(ShareDecision.useClipboard(text = null, uriCount = 1, mime = "application/pdf", size = 10))
    }

    @Test
    fun textWithAttachmentUsesFile() {
        assertFalse(ShareDecision.useClipboard(text = "caption", uriCount = 1, mime = "image/png", size = 10))
    }
}
