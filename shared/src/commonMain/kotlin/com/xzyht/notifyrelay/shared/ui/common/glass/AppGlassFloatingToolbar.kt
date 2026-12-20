package com.xzyht.notifyrelay.shared.ui.common.glass

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassFloatingToolbar
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 玻璃悬浮工具栏。
 *
 * 玻璃形态委托给 miuix 的 [GlassFloatingToolbar]：背景模糊、材质颜色层、边缘描边与投影由上游绘制，
 * 样式、材质与表面不透明度取 [AppGlass.LocalAppearance]。请求的采样源正在录制（自采样）或缺失时
 * 由上游按不透明底色回退。表面必须画在采样录制层之外。
 *
 * @param backdrop 页面采样源；为 null 或自采样时退化为底色填充。
 * @param cornerRadius 工具栏圆角。
 * @param content 工具栏内容。
 */
@Composable
fun AppFloatingToolbar(
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    content: @Composable () -> Unit,
) {
    val appearance = AppGlass.LocalAppearance.current
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val effectiveBackdrop = AppGlass.resolveBackdrop(backdrop)
    GlassFloatingToolbar(
        modifier = modifier,
        backdrop = effectiveBackdrop,
        cornerRadius = cornerRadius,
        surfaceAlpha = appearance.surfaceAlphaMultiplier,
        style = appearance.style(isDark),
        material = appearance.material(),
        fill = MiuixTheme.colorScheme.surfaceContainer,
        content = content,
    )
}
