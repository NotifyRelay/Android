package com.xzyht.notifyrelay.data

import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpyDefaults
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.VirtualButtonAction
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.VirtualButtonLayout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 虚拟按钮布局编解码契约测试。 */
class VirtualButtonLayoutTest {
    @Test
    fun defaultLayoutParsesEveryButton() {
        val items = VirtualButtonLayout.parse(ScrcpyDefaults.VIRTUAL_BUTTONS_LAYOUT)
        assertEquals(VirtualButtonAction.entries.size, items.size)
        assertEquals(VirtualButtonAction.MORE, items.first().action)
        assertTrue(items.first().showOutside)
    }

    @Test
    fun blankLayoutFallsBackToDefault() {
        assertEquals(
            VirtualButtonLayout.parse(ScrcpyDefaults.VIRTUAL_BUTTONS_LAYOUT),
            VirtualButtonLayout.parse(""),
        )
    }

    @Test
    fun unknownEntriesIgnoredAndMissingButtonsAppended() {
        val items = VirtualButtonLayout.parse("home:1,unknown:0")
        assertEquals(VirtualButtonAction.HOME, items.first().action)
        assertTrue(items.first().showOutside)
        assertEquals(VirtualButtonAction.entries.size, items.size)
        assertTrue(items.drop(1).none { it.showOutside })
    }

    @Test
    fun encodeRoundTrips() {
        val items = VirtualButtonLayout.parse(ScrcpyDefaults.VIRTUAL_BUTTONS_LAYOUT)
        assertEquals(items, VirtualButtonLayout.parse(VirtualButtonLayout.encode(items)))
    }

    @Test
    fun splitSeparatesOutsideAndMoreMenu() {
        val items = VirtualButtonLayout.parse("home:1,back:0,more:1")
        val (outside, more) = VirtualButtonLayout.split(items)
        assertTrue(outside.contains(VirtualButtonAction.HOME))
        assertTrue(outside.contains(VirtualButtonAction.MORE))
        assertTrue(more.contains(VirtualButtonAction.BACK))
    }
}
