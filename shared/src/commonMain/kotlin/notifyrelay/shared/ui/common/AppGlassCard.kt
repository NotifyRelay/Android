package notifyrelay.shared.ui.common

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardColors
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/**
 * 按玻璃开关分流的卡片。
 *
 * 宿主提供了采样源（玻璃渲染开启）时卡片自身是玻璃表面：以页面采样源为背景做模糊，
 * 叠加材质颜色层、受光边缘与投影，卡片内容绘在表面之上。否则用 miuix 的 [Card] 并保留调用方配色。
 *
 * 卡片绘制在页面录制层内部，[LocalGlassBackdrop] 由宿主在录制层之外建立，
 * 因此采样的是页面内容而非卡片自身。
 *
 * 材质取 [GlassMaterials.puredThinGlass]（20dp 模糊），关闭尺寸小、数量多的表面才会突出的折射：
 * 卡片在一页里常成组出现，每个实例一次采样，折射会让着色器开销随实例数线性上升。
 *
 * @param modifier 应用于卡片的修饰符。
 * @param cornerRadius 卡片圆角。
 * @param insideMargin 卡片内边距。
 * @param colors 卡片配色；玻璃形态下卡片本身不着色，配色只决定内容色。
 * @param pressFeedbackType 按压反馈类型。
 * @param showIndication 是否显示按下指示。
 * @param holdDownState 是否处于长按状态。
 * @param onLongPress 长按回调。
 * @param onClick 点击回调；为 null 时卡片不响应点击。
 * @param content 卡片内容。
 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = GlassCardDefaults.CornerRadius,
    insideMargin: PaddingValues = GlassCardDefaults.InsideMargin,
    colors: CardColors? = null,
    pressFeedbackType: PressFeedbackType = PressFeedbackType.None,
    showIndication: Boolean = false,
    holdDownState: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val backdrop = LocalGlassBackdrop.current
    if (backdrop != null) {
        val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
        val glassModifier =
            rememberGlassSurface(
                backdrop = backdrop,
                shape = remember(cornerRadius) { GlassShape(cornerRadius) },
                material = GlassMaterials.puredThinGlass(isDark),
                isDark = isDark,
            )
        Card(
            modifier = modifier.then(glassModifier),
            cornerRadius = cornerRadius,
            insideMargin = insideMargin,
            colors =
                CardColors(
                    color = Color.Transparent,
                    contentColor = colors?.contentColor ?: MiuixTheme.colorScheme.onSurfaceContainer,
                ),
            pressFeedbackType = pressFeedbackType,
            showIndication = showIndication,
            holdDownState = holdDownState,
            onClick = onClick,
            onLongPress = onLongPress,
            content = content,
        )
        return
    }

    Card(
        modifier = modifier,
        cornerRadius = cornerRadius,
        insideMargin = insideMargin,
        colors = colors ?: CardDefaults.defaultColors(),
        pressFeedbackType = pressFeedbackType,
        showIndication = showIndication,
        holdDownState = holdDownState,
        onClick = onClick,
        onLongPress = onLongPress,
        content = content,
    )
}
