package com.xzyht.notifyrelay.shared.ui.pages.history

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged

/**
 * 历史页面当前是否处于导航转场。
 *
 * 由处于 NavDisplay 路由内容内的历史页面读取 [top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope] 后提供；
 * 默认 false，供不在 NavDisplay 路由内容内的调用方（如独立 Activity 的通知字段转储页）使用。
 */
val LocalHistoryCardTransitionRunning = compositionLocalOf { false }

/**
 * 历史卡片的文字滚动激活态。
 *
 * [active] 在鼠标悬停或焦点落在卡片上时为 true；[modifier] 挂在卡片最外层记录这两种状态。
 * 导航转场进行中时激活态保持为 false，转场结束后按悬停或焦点重新生效。
 */
class HistoryCardScrollActivation internal constructor(
    val active: Boolean,
    val modifier: Modifier,
)

/**
 * 收集一张历史卡片的文字滚动激活态。
 *
 * 只用于历史列表里的卡片：未悬停且未聚焦时卡片内的 MarqueeText 停在起始位置并以省略号截断。
 */
@Composable
fun rememberHistoryCardScrollActivation(): HistoryCardScrollActivation {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }
    val transitionRunning = LocalHistoryCardTransitionRunning.current
    val modifier =
        remember(interactionSource) {
            Modifier
                .hoverable(interactionSource)
                .onFocusChanged { focused = it.isFocused || it.hasFocus }
        }
    return HistoryCardScrollActivation(active = (hovered || focused) && !transitionRunning, modifier = modifier)
}
