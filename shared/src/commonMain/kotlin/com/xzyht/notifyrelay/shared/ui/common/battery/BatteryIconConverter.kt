package com.xzyht.notifyrelay.shared.ui.common.battery

import androidx.compose.ui.graphics.Color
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
import top.yukonga.miuix.kmp.symbol.VariableSymbol

/**
 * 电池图标转换器：按电量与充电状态给出符号图标与颜色。
 *
 * 符号取自 miuix 的 `MiuixIcons.Symbol.BatteryNew*`，按 10% 档位分充电与未充电两种；
 * 图标库最低档为 10%，0%~9% 归入 10% 档。
 *
 * 充电状态在接口上统一用 Boolean 表达；平台侧的充电状态字符只在 isCharging 里归一一次，
 * 调用方不再各自转换。
 */
object BatteryIconConverter {
    /** 充电中的电量颜色：所有电量档位统一使用。 */
    val CHARGING_COLOR = Color(0xFF00FFE1)

    /** 未充电时的正常电量颜色（40% 及以上）。 */
    val NORMAL_COLOR = Color(0xFF00FFE1)

    /** 未充电时的低电量颜色（20%~40%）。 */
    val LOW_COLOR = Color(0xFFFF8C00)

    /** 未充电时的危险电量颜色（20% 以下）。 */
    val CRITICAL_COLOR = Color(0xFFFF0000)

    /** 无电量数据时的颜色。 */
    val UNKNOWN_COLOR = Color(0xFF808080)

    /**
     * 充电状态字符是否为充电中。
     *
     * 1 为充电；0 未充电；* 未知，按未充电处理。
     */
    fun isCharging(chargingState: Char): Boolean = chargingState == '1'

    /**
     * 根据电池电量和充电状态获取对应的 miuix 电池符号。
     *
     * 电量钳制到 0~100；0%~9% 与 10% 共用最低档符号。
     *
     * @param batteryLevel 电池电量，范围 0-100
     * @param charging 是否正在充电
     * @return 对应的 miuix 电池符号
     */
    fun icon(
        batteryLevel: Int,
        charging: Boolean,
    ): VariableSymbol {
        val clampedLevel = batteryLevel.coerceIn(0, 100)
        return if (charging) {
            when {
                clampedLevel >= 100 -> MiuixIcons.Symbol.BatteryNew100Charging
                clampedLevel >= 90 -> MiuixIcons.Symbol.BatteryNew90Charging
                clampedLevel >= 80 -> MiuixIcons.Symbol.BatteryNew80Charging
                clampedLevel >= 70 -> MiuixIcons.Symbol.BatteryNew70Charging
                clampedLevel >= 60 -> MiuixIcons.Symbol.BatteryNew60Charging
                clampedLevel >= 50 -> MiuixIcons.Symbol.BatteryNew50Charging
                clampedLevel >= 40 -> MiuixIcons.Symbol.BatteryNew40Charging
                clampedLevel >= 30 -> MiuixIcons.Symbol.BatteryNew30Charging
                clampedLevel >= 20 -> MiuixIcons.Symbol.BatteryNew20Charging
                else -> MiuixIcons.Symbol.BatteryNew10Charging
            }
        } else {
            when {
                clampedLevel >= 100 -> MiuixIcons.Symbol.BatteryNew100Normal
                clampedLevel >= 90 -> MiuixIcons.Symbol.BatteryNew90Normal
                clampedLevel >= 80 -> MiuixIcons.Symbol.BatteryNew80Normal
                clampedLevel >= 70 -> MiuixIcons.Symbol.BatteryNew70Normal
                clampedLevel >= 60 -> MiuixIcons.Symbol.BatteryNew60Normal
                clampedLevel >= 50 -> MiuixIcons.Symbol.BatteryNew50Normal
                clampedLevel >= 40 -> MiuixIcons.Symbol.BatteryNew40Normal
                clampedLevel >= 30 -> MiuixIcons.Symbol.BatteryNew30Normal
                clampedLevel >= 20 -> MiuixIcons.Symbol.BatteryNew20Normal
                else -> MiuixIcons.Symbol.BatteryNew10Normal
            }
        }
    }

    /** 以平台充电状态字符取符号；字符归一由本类承担。 */
    fun icon(
        batteryLevel: Int,
        chargingState: Char,
    ): VariableSymbol = icon(batteryLevel, isCharging(chargingState))

    /**
     * 根据电池电量与充电状态返回对应颜色。
     *
     * 充电中一律用 CHARGING_COLOR，不按电量分档；未充电时 40% 及以上为 NORMAL_COLOR、
     * 20%~40% 为 LOW_COLOR、20% 以下为 CRITICAL_COLOR。
     *
     * @param batteryLevel 电池电量，范围 0-100
     * @param charging 是否正在充电
     */
    fun color(
        batteryLevel: Int,
        charging: Boolean,
    ): Color {
        if (charging) return CHARGING_COLOR
        val clampedLevel = batteryLevel.coerceIn(0, 100)
        return when {
            clampedLevel >= 40 -> NORMAL_COLOR
            clampedLevel >= 20 -> LOW_COLOR
            else -> CRITICAL_COLOR
        }
    }

    /** 以平台充电状态字符取颜色；字符归一由本类承担。 */
    fun color(
        batteryLevel: Int,
        chargingState: Char,
    ): Color = color(batteryLevel, isCharging(chargingState))

    /**
     * 电量快照的符号与颜色。
     *
     * 无电量数据时给满格未充电符号与 UNKNOWN_COLOR。
     *
     * @param batteryLevel 电量；小于 0 表示无数据
     * @param charging 是否正在充电
     */
    fun symbolAndColor(
        batteryLevel: Int,
        charging: Boolean,
    ): Pair<VariableSymbol, Color> =
        if (batteryLevel >= 0) {
            icon(batteryLevel, charging) to color(batteryLevel, charging)
        } else {
            icon(100, false) to UNKNOWN_COLOR
        }
}
