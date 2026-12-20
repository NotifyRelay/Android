package com.xzyht.notifyrelay.shared.ui.common.glass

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
 * 页面卡片。
 *
 * 玻璃开关开启时用 [GlassCard] 的半透明填充，关闭时用普通 [Card]。本卡片不取景：它画在页面
 * 内容流里，而页面内容正是采样源的录制对象，任何页内表面读该源都会让同一次绘制既写图层又读
 * 图层（桌面端栈溢出退出、Android 端 RenderThread 收到 SIGSEGV）。玻璃观感由卡片所在的玻璃
 * 表面提供：[AppDialog]、[AppBottomSheet] 的弹窗材质与页面外壳的顶栏、底栏、页签栏、悬浮工具栏。
 *
 * @param modifier 应用于卡片的修饰符。
 * @param cornerRadius 卡片圆角。
 * @param insideMargin 卡片内边距。
 * @param colors 卡片配色；为 null 时取当前形态的默认配色。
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
    if (AppGlass.LocalEnabled.current) {
        GlassCard(
            modifier = modifier,
            cornerRadius = cornerRadius,
            insideMargin = insideMargin,
            colors = colors ?: GlassCardDefaults.colors(),
            pressFeedbackType = pressFeedbackType,
            showIndication = showIndication,
            holdDownState = holdDownState,
            onClick = onClick,
            onLongPress = onLongPress,
            content = content,
        )
    } else {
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
}
