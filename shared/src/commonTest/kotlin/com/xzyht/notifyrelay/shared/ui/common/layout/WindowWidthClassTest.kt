package com.xzyht.notifyrelay.shared.ui.common.layout

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** 窗口宽度分级在断点边界上的归属。 */
class WindowWidthClassTest {
    @Test
    fun compactBelowMediumBreakpoint() {
        assertEquals(WindowWidthClass.Compact, windowWidthClassOf(0.dp))
        assertEquals(WindowWidthClass.Compact, windowWidthClassOf(360.dp))
        assertEquals(WindowWidthClass.Compact, windowWidthClassOf(599.dp))
    }

    @Test
    fun mediumBetweenBreakpoints() {
        assertEquals(WindowWidthClass.Medium, windowWidthClassOf(600.dp))
        assertEquals(WindowWidthClass.Medium, windowWidthClassOf(800.dp))
        assertEquals(WindowWidthClass.Medium, windowWidthClassOf(839.dp))
    }

    @Test
    fun expandedFromLargeBreakpoint() {
        assertEquals(WindowWidthClass.Expanded, windowWidthClassOf(840.dp))
        assertEquals(WindowWidthClass.Expanded, windowWidthClassOf(1200.dp))
    }
}
