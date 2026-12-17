package com.xzyht.notifyrelay.shared.ui.common.glass

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 页面侧边面板的玻璃表面。
 *
 * 玻璃开关关闭时铺主题底色；开启时取 [backdrop] 画玻璃材质，请求的源正在录制时回落到底色。
 * 样式与材质统一读 [AppGlass.LocalAppearance]，调用方不直接引用 miuix 的 glassPanel。
 *
 * @param backdrop 面板取景的采样源；为 null 时不画玻璃。
 * @param shape 面板轮廓。
 */
@androidx.compose.runtime.Composable
fun Modifier.appPanelSurface(
    backdrop: Backdrop?,
    shape: GlassShape,
): Modifier {
    val colorScheme = MiuixTheme.colorScheme
    val surfaceColor = Modifier.background(colorScheme.background)
    if (!AppGlass.LocalEnabled.current) return this.then(surfaceColor)
    val resolved = AppGlass.resolveBackdrop(backdrop) ?: return this.then(surfaceColor)
    val appearance = AppGlass.LocalAppearance.current
    val isDark = colorScheme.background.luminance() < 0.5f
    return this.then(
        glassPanel(
            backdrop = resolved,
            shape = shape,
            style = appearance.style(isDark),
            material = appearance.material(),
            shading = false,
            fallback = surfaceColor,
        ),
    )
}
