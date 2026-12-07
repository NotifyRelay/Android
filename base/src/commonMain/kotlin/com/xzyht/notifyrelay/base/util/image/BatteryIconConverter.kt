package com.xzyht.notifyrelay.base.util.image

import androidx.compose.ui.graphics.Color

/**
 * 电池图标转换器：按电量与充电状态给出字形与颜色。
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
     * 根据电池电量和充电状态获取对应的 Segoe MDL2 图标。
     *
     * @param batteryLevel 电池电量，范围 0-100
     * @param charging 是否正在充电
     * @return 对应的 Segoe MDL2 图标 Unicode 字符
     */
    fun icon(
        batteryLevel: Int,
        charging: Boolean,
    ): String {
        val clampedLevel = batteryLevel.coerceIn(0, 100)
        return if (charging) {
            when {
                clampedLevel >= 100 -> "\uEA93" // 充电完成
                clampedLevel >= 90 -> "\uE83E"
                clampedLevel >= 80 -> "\uE862"
                clampedLevel >= 70 -> "\uE861"
                clampedLevel >= 60 -> "\uE860"
                clampedLevel >= 50 -> "\uE85F"
                clampedLevel >= 40 -> "\uE85E"
                clampedLevel >= 30 -> "\uE85D"
                clampedLevel >= 20 -> "\uE85C"
                clampedLevel >= 10 -> "\uE85B"
                else -> "\uE85A"
            }
        } else {
            when {
                clampedLevel >= 100 -> "\uE83F"
                clampedLevel >= 90 -> "\uE859"
                clampedLevel >= 80 -> "\uE858"
                clampedLevel >= 70 -> "\uE857"
                clampedLevel >= 60 -> "\uE856"
                clampedLevel >= 50 -> "\uE855"
                clampedLevel >= 40 -> "\uE854"
                clampedLevel >= 30 -> "\uE853"
                clampedLevel >= 20 -> "\uE852"
                clampedLevel >= 10 -> "\uE851"
                else -> "\uE850"
            }
        }
    }

    /** 以平台充电状态字符取图标；字符归一由本类承担。 */
    fun icon(
        batteryLevel: Int,
        chargingState: Char,
    ): String = icon(batteryLevel, isCharging(chargingState))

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
     * 电量快照的字形与颜色。
     *
     * 无电量数据时给满格未充电字形与 UNKNOWN_COLOR。
     *
     * @param batteryLevel 电量；小于 0 表示无数据
     * @param charging 是否正在充电
     */
    fun glyphAndColor(
        batteryLevel: Int,
        charging: Boolean,
    ): Pair<String, Color> =
        if (batteryLevel >= 0) {
            icon(batteryLevel, charging) to color(batteryLevel, charging)
        } else {
            icon(100, false) to UNKNOWN_COLOR
        }
}
