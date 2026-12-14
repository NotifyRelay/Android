package com.xzyht.notifyrelay.shared.ui.common.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 页面顶部模糊带的高度：列表滚进这条带时逐渐清晰。 */
val AppGlassTopFadeHeight: Dp = 24.dp

/**
 * 页面顶部渐进模糊带。
 *
 * 没有顶栏的页面（历史、超级岛、文件传输）用它做滚动时的顶部过渡：列表条目滚到这条带上时
 * 逐渐被模糊并淡出，不再在页面顶端硬切。
 *
 * 读 [AppGlass.LocalBackdrop] 取景，必须与录制层互为兄弟节点；写在录制层内部会自采样。
 * 玻璃开关关闭或没有采样源时退化为一条底色渐隐带，仍能盖住硬切。
 *
 * @param modifier 应用于这条带的修饰符；通常用来把它对齐到页面顶端。
 * @param height 带的高度。
 * @param blurRadius 满强度处的模糊半径（dp）。
 * @param tintAlpha 叠加在模糊之上的底色不透明度。
 */
@Composable
fun AppGlassTopFade(
    modifier: Modifier = Modifier,
    height: Dp = AppGlassTopFadeHeight,
    blurRadius: Float = 18f,
    tintAlpha: Float = 0.35f,
) {
    val backdrop = AppGlass.LocalBackdrop.current
    val surface = MiuixTheme.colorScheme.background
    val scrim =
        remember(surface) {
            Brush.verticalGradient(
                0f to surface.copy(alpha = 0.92f),
                0.45f to surface.copy(alpha = 0.5f),
                1f to Color.Transparent,
            )
        }
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(height)
                .then(
                    if (backdrop == null) {
                        Modifier
                    } else {
                        Modifier.progressiveTextureBlur(
                            backdrop = backdrop,
                            shape = RectangleShape,
                            blurRadius = blurRadius,
                            gradient = ProgressiveBlur.Top.copy(curve = 2.2f),
                            colors =
                                BlurDefaults.blurColors(
                                    blendColors = listOf(BlendColorEntry(surface.copy(alpha = tintAlpha))),
                                ),
                        )
                    },
                )
                // 渐隐底色落在模糊之上：玻璃关闭时这条带就是唯一的过渡。
                .drawWithContent {
                    drawContent()
                    drawRect(brush = scrim)
                },
    )
}
