package notifyrelay.shared.ui.common

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardColors
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/**
 * 页面卡片。
 *
 * 卡片位于页面内容之中，玻璃采样范围收敛到底栏后卡片不取样，一律使用 miuix 的 [Card]；
 * 被录制的子树里再叠加取景层会让同一次绘制读取自身。
 *
 * @param modifier 应用于卡片的修饰符。
 * @param cornerRadius 卡片圆角。
 * @param insideMargin 卡片内边距。
 * @param colors 卡片配色；为 null 时取默认配色。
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
