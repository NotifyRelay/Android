package com.xzyht.notifyrelay.shared.ui.common.battery

import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew100Charging
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew100Normal
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew10Charging
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew10Normal
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew20Charging
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew20Normal
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew30Charging
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew30Normal
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew40Charging
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew40Normal
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew50Charging
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew50Normal
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew60Charging
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew60Normal
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew70Charging
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew70Normal
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew80Charging
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew80Normal
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew90Charging
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew90Normal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

/** 电池符号与颜色映射的契约。 */
class BatteryIconConverterTest {
    @Test
    fun normalSymbolsMatchTenPercentTiers() {
        val expected =
            listOf(
                100 to MiuixIcons.Symbol.BatteryNew100Normal,
                99 to MiuixIcons.Symbol.BatteryNew90Normal,
                90 to MiuixIcons.Symbol.BatteryNew90Normal,
                89 to MiuixIcons.Symbol.BatteryNew80Normal,
                80 to MiuixIcons.Symbol.BatteryNew80Normal,
                70 to MiuixIcons.Symbol.BatteryNew70Normal,
                60 to MiuixIcons.Symbol.BatteryNew60Normal,
                50 to MiuixIcons.Symbol.BatteryNew50Normal,
                40 to MiuixIcons.Symbol.BatteryNew40Normal,
                30 to MiuixIcons.Symbol.BatteryNew30Normal,
                20 to MiuixIcons.Symbol.BatteryNew20Normal,
                10 to MiuixIcons.Symbol.BatteryNew10Normal,
                9 to MiuixIcons.Symbol.BatteryNew10Normal,
                0 to MiuixIcons.Symbol.BatteryNew10Normal,
            )
        for ((level, symbol) in expected) {
            assertSame(symbol, BatteryIconConverter.icon(level, charging = false), "未充电 $level%")
        }
    }

    @Test
    fun chargingSymbolsMatchTenPercentTiers() {
        val expected =
            listOf(
                100 to MiuixIcons.Symbol.BatteryNew100Charging,
                99 to MiuixIcons.Symbol.BatteryNew90Charging,
                90 to MiuixIcons.Symbol.BatteryNew90Charging,
                89 to MiuixIcons.Symbol.BatteryNew80Charging,
                80 to MiuixIcons.Symbol.BatteryNew80Charging,
                70 to MiuixIcons.Symbol.BatteryNew70Charging,
                60 to MiuixIcons.Symbol.BatteryNew60Charging,
                50 to MiuixIcons.Symbol.BatteryNew50Charging,
                40 to MiuixIcons.Symbol.BatteryNew40Charging,
                30 to MiuixIcons.Symbol.BatteryNew30Charging,
                20 to MiuixIcons.Symbol.BatteryNew20Charging,
                10 to MiuixIcons.Symbol.BatteryNew10Charging,
                9 to MiuixIcons.Symbol.BatteryNew10Charging,
                0 to MiuixIcons.Symbol.BatteryNew10Charging,
            )
        for ((level, symbol) in expected) {
            assertSame(symbol, BatteryIconConverter.icon(level, charging = true), "充电中 $level%")
        }
    }

    @Test
    fun outOfRangeLevelsAreClamped() {
        assertSame(MiuixIcons.Symbol.BatteryNew100Normal, BatteryIconConverter.icon(150, charging = false))
        assertSame(MiuixIcons.Symbol.BatteryNew10Normal, BatteryIconConverter.icon(-5, charging = false))
        assertSame(MiuixIcons.Symbol.BatteryNew100Charging, BatteryIconConverter.icon(150, charging = true))
        assertSame(MiuixIcons.Symbol.BatteryNew10Charging, BatteryIconConverter.icon(-5, charging = true))
    }

    @Test
    fun chargingStateCharIsNormalized() {
        assertSame(MiuixIcons.Symbol.BatteryNew50Charging, BatteryIconConverter.icon(50, '1'))
        assertSame(MiuixIcons.Symbol.BatteryNew50Normal, BatteryIconConverter.icon(50, '0'))
        assertSame(MiuixIcons.Symbol.BatteryNew50Normal, BatteryIconConverter.icon(50, '*'))
        assertEquals(true, BatteryIconConverter.isCharging('1'))
        assertEquals(false, BatteryIconConverter.isCharging('0'))
        assertEquals(false, BatteryIconConverter.isCharging('*'))
    }

    @Test
    fun colorsKeepThresholdsAndChargingColor() {
        assertEquals(BatteryIconConverter.CHARGING_COLOR, BatteryIconConverter.color(0, charging = true))
        assertEquals(BatteryIconConverter.CHARGING_COLOR, BatteryIconConverter.color(100, charging = true))
        assertEquals(BatteryIconConverter.NORMAL_COLOR, BatteryIconConverter.color(40, charging = false))
        assertEquals(BatteryIconConverter.LOW_COLOR, BatteryIconConverter.color(39, charging = false))
        assertEquals(BatteryIconConverter.LOW_COLOR, BatteryIconConverter.color(20, charging = false))
        assertEquals(BatteryIconConverter.CRITICAL_COLOR, BatteryIconConverter.color(19, charging = false))
        assertEquals(BatteryIconConverter.LOW_COLOR, BatteryIconConverter.color(25, '0'))
        assertEquals(BatteryIconConverter.CHARGING_COLOR, BatteryIconConverter.color(25, '1'))
    }

    @Test
    fun symbolAndColorHandlesMissingBattery() {
        val (symbol, color) = BatteryIconConverter.symbolAndColor(batteryLevel = -1, charging = true)
        assertSame(MiuixIcons.Symbol.BatteryNew100Normal, symbol)
        assertEquals(BatteryIconConverter.UNKNOWN_COLOR, color)

        val (knownSymbol, knownColor) = BatteryIconConverter.symbolAndColor(batteryLevel = 55, charging = true)
        assertSame(MiuixIcons.Symbol.BatteryNew50Charging, knownSymbol)
        assertEquals(BatteryIconConverter.CHARGING_COLOR, knownColor)
    }
}
