package com.xzyht.notifyrelay.shared.ui.common.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 悬浮工具栏默认外边距，与 miuix 的 `GlassFloatingToolbar` 一致。 */
private val ToolbarOutsidePadding = PaddingValues(12.dp, 8.dp)

/**
 * 透明采样的玻璃悬浮工具栏。
 *
 * `material = null` 时 miuix 的玻璃表面不带任何颜色层，只画模糊后的背景，因此工具栏背景是透明的、
 * 能看见它身后被采样的内容。`shading` 固定为 false：开启它会调用含数组构造的折射 shader，部分设备
 * 的 RuntimeShader 编译器不支持该语法而崩溃。
 *
 * 模糊半径取 [AppGlass.LocalAppearance] 的 `blurRadius`，写进 style 的 `blur.small`；不透明度经
 * `alpha` 作用于整个表面。表面必须画在采样录制层之外，否则会自采样。
 *
 * @param backdrop 页面采样源；为 null 时退化为底色填充。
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
    val shape = remember(cornerRadius) { GlassShape(cornerRadius) }
    val effectiveBackdrop = AppGlass.resolveBackdrop(backdrop)
    val style =
        appearance.style(isDark).let { base ->
            base.copy(blur = base.blur.copy(small = appearance.blurRadius * GlassDefaults.SourceDensity))
        }
    Box(
        modifier =
            modifier
                .padding(ToolbarOutsidePadding)
                .glassPanel(
                    backdrop = effectiveBackdrop,
                    shape = shape,
                    style = style,
                    alpha = appearance.surfaceAlphaMultiplier,
                    material = null,
                    stroke = null,
                    shadow = GlassShadows.Regular,
                    shading = false,
                    fallback =
                        if (effectiveBackdrop == null) {
                            Modifier.clip(shape).background(MiuixTheme.colorScheme.surfaceContainer)
                        } else {
                            null
                        },
                )
                // 消费点击，避免穿透到被工具栏遮住的内容。
                .pointerInput(Unit) { detectTapGestures { /* 吞掉点击 */ } },
    ) {
        content()
    }
}
