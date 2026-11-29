package notifyrelay.shared.ui.common

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardColors
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/**
 * 按玻璃开关分流的卡片。
 *
 * 宿主提供了采样源（玻璃渲染开启）时用 [GlassCard]，否则用 miuix 的 [Card]。
 *
 * 玻璃卡片本身不采样背景，只画一层半透明填充，使下方玻璃材质仍可见。
 *
 * @param modifier 应用于卡片的修饰符。
 * @param cornerRadius 卡片圆角。
 * @param insideMargin 卡片内边距。
 * @param colors 卡片配色；为 null 时取各自实现的默认配色。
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
    val resolvedColors = colors ?: if (backdrop != null) GlassCardDefaults.colors() else CardDefaults.defaultColors()
    if (backdrop != null) {
        GlassCard(
            modifier = modifier,
            cornerRadius = cornerRadius,
            insideMargin = insideMargin,
            colors = resolvedColors,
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
        colors = resolvedColors,
        pressFeedbackType = pressFeedbackType,
        showIndication = showIndication,
        holdDownState = holdDownState,
        onClick = onClick,
        onLongPress = onLongPress,
        content = content,
    )
}
