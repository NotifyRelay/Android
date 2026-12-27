package com.xzyht.notifyrelay.desktop.platform

import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BluetoothSpeakerMatchTest {
    @kotlin.test.Test
    fun matchesExactAndMacSuffixNames() {
        assertTrue(BluetoothSpeakerMatch.matches("小爱音箱", listOf("小爱音箱")))
        assertTrue(BluetoothSpeakerMatch.matches("小爱音箱", listOf("小爱音箱-4785")))
        assertTrue(BluetoothSpeakerMatch.matches("小爱音箱-4785", listOf("小爱音箱")))
        assertTrue(BluetoothSpeakerMatch.matches("Xiaoai", listOf("xiaoai_1")))
    }

    @kotlin.test.Test
    fun rejectsDifferentModelsAndUnrelatedNames() {
        assertFalse(BluetoothSpeakerMatch.matches("小爱音箱", listOf("小爱音箱Pro")))
        assertFalse(BluetoothSpeakerMatch.matches("小爱音箱", listOf("客厅音箱-4785")))
        assertFalse(BluetoothSpeakerMatch.matches("小爱音箱", listOf("小爱音箱Pro-4785")))
        assertFalse(BluetoothSpeakerMatch.matches("", listOf("小爱音箱")))
        assertFalse(BluetoothSpeakerMatch.matches("小爱音箱", listOf("")))
    }
}
