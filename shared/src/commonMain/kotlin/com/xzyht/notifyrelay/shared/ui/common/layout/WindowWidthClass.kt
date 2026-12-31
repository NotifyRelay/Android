package com.xzyht.notifyrelay.shared.ui.common.layout

import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

/**
 * 窗口宽度分级。
 *
 * 边界取 600dp 与 840dp：小于 600dp 是手机形态，600dp 至 840dp 是折叠屏内屏与平板竖屏，
 * 840dp 及以上是平板横屏与桌面宽窗口。分级以窗口宽度为准，不看屏幕方向，分屏窗口按自身宽度判定。
 */
enum class WindowWidthClass {
    /** 宽度小于 600dp。 */
    Compact,

    /** 宽度 600dp 至 840dp（不含）。 */
    Medium,

    /** 宽度 840dp 及以上。 */
    Expanded,
}

/** 中屏下界。 */
val MediumWidthBreakpoint = 600.dp

/** 大屏下界。 */
val ExpandedWidthBreakpoint = 840.dp

/** 按窗口宽度换算分级；调用方传入当前布局允许的最大宽度。 */
@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
fun windowWidthClassOf(width: Dp): WindowWidthClass =
    when (WindowSizeClass.calculateFromSize(DpSize(width, 0.dp)).widthSizeClass) {
        WindowWidthSizeClass.Compact -> WindowWidthClass.Compact
        WindowWidthSizeClass.Medium -> WindowWidthClass.Medium
        WindowWidthSizeClass.Expanded -> WindowWidthClass.Expanded
        else -> WindowWidthClass.Compact
    }
