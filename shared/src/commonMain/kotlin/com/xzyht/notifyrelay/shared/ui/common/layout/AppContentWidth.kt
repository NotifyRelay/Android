package com.xzyht.notifyrelay.shared.ui.common.layout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 正文内容的最大宽度。
 *
 * 取 760dp：在约 1200dp 宽的窗口上等于 12 栏栅格缩进 4 栏后剩下的 8 栏宽度。
 * 小于该宽度的窗口不生效，超过后内容居中留白，避免行宽随窗口无限拉伸。
 */
val AppContentMaxWidth = 760.dp

/**
 * 把 [content] 收进居中的最大宽度容器。
 *
 * 外壳铺满可用宽度并顶部居中，内层限制到 [maxWidth]。玻璃页面的限宽必须放在采样录制层
 * 内侧：录制层要铺满窗口，顶栏与底栏才能取到身后的内容。
 *
 * @param modifier 外层容器的修饰符。
 * @param maxWidth 内容最大宽度，超出后居中留白。
 * @param content 内容。
 */
@Composable
fun AppCenteredWidth(
    modifier: Modifier = Modifier,
    maxWidth: Dp = AppContentMaxWidth,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(modifier = Modifier.widthIn(max = maxWidth), content = content)
    }
}
