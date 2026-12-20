package com.xzyht.notifyrelay.shared.ui.common.glass

import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import top.yukonga.miuix.kmp.blur.Backdrop
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertSame

/** 自采样守卫：请求的源出现在当前录制栈中时不取景，其余情况原样返回。 */
class GlassSamplingGuardTest {
    private class FakeBackdrop : Backdrop {
        override val isCoordinatesDependent: Boolean = false

        override fun DrawScope.drawBackdrop(
            density: Density,
            coordinates: LayoutCoordinates?,
            layerBlock: (GraphicsLayerScope.() -> Unit)?,
            downscaleFactor: Float,
        ) {}
    }

    @Test
    fun returnsRequestedBackdropWhenNotRecording() {
        val page = FakeBackdrop()
        assertSame(page, samplingBackdropOf(page, emptyList()))
    }

    @Test
    fun returnsRequestedBackdropWhenAnotherBackdropIsRecording() {
        val page = FakeBackdrop()
        val tab = FakeBackdrop()
        assertSame(page, samplingBackdropOf(page, listOf<Backdrop>(tab)))
    }

    @Test
    fun returnsNullWhenRequestedBackdropIsBeingRecorded() {
        val page = FakeBackdrop()
        assertNull(samplingBackdropOf(page, listOf<Backdrop>(page)))
    }

    @Test
    fun returnsNullWhenRequestedBackdropIsAnOuterRecordingLayer() {
        val outer = FakeBackdrop()
        val inner = FakeBackdrop()
        val requested = FakeBackdrop()
        assertNull(samplingBackdropOf(outer, listOf<Backdrop>(outer, inner)))
        assertSame(requested, samplingBackdropOf(requested, listOf<Backdrop>(outer, inner)))
    }

    @Test
    fun returnsNullForNullRequest() {
        assertNull(samplingBackdropOf<Backdrop>(null, emptyList()))
    }
}
