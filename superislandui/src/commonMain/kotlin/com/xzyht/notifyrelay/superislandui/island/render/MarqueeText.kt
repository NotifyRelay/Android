package com.xzyht.notifyrelay.superislandui.island.render

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import top.yukonga.miuix.kmp.basic.Text

/**
 * 自动滚动文本组件
 * 支持自适应容器边界：
 * - 当文本长度未超过容器宽度时，文本不滚动，自适应撑开容器
 * - 当文本长度超过容器宽度时，自动实现滚动效果
 *
 * 滚动由 Compose Foundation 的 [basicMarquee] 承担。
 *
 * @param text 要显示的文本内容
 * @param style 文本样式
 * @param color 文本颜色
 * @param baseSpeedPxPerSec 基础滚动速度，单位为像素/秒，默认100f
 * @param pauseMillis 滚动开始前的停顿时间，单位为毫秒，默认0
 * @param maxWidth 最大宽度限制（像素）；为 null 时使用父容器宽度
 * @param endPauseMillis 一轮滚动结束到下一轮开始前的停留时间，单位为毫秒，默认300
 * @param enabled 是否允许滚动；false 时停在起始位置并以省略号截断超长文本
 */
@Composable
fun MarqueeText(
    text: String,
    style: TextStyle,
    color: Color,
    baseSpeedPxPerSec: Float = 100f,
    pauseMillis: Int = 0,
    maxWidth: Int? = null,
    endPauseMillis: Int = 300,
    enabled: Boolean = true,
) {
    MarqueeText(
        text = AnnotatedString(text),
        style = style,
        color = color,
        baseSpeedPxPerSec = baseSpeedPxPerSec,
        pauseMillis = pauseMillis,
        maxWidth = maxWidth,
        endPauseMillis = endPauseMillis,
        enabled = enabled,
    )
}

/**
 * 自动滚动文本组件：内容为带样式片段的富文本。
 *
 * @param text 要显示的富文本内容
 * @param style 文本样式
 * @param color 文本颜色；富文本片段自带的颜色优先
 * @param baseSpeedPxPerSec 基础滚动速度，单位为像素/秒
 * @param pauseMillis 滚动开始前的停顿时间，单位为毫秒
 * @param maxWidth 最大宽度限制（像素）；为 null 时使用父容器宽度
 * @param endPauseMillis 一轮滚动结束到下一轮开始前的停留时间，单位为毫秒
 * @param enabled 是否允许滚动；false 时停在起始位置并以省略号截断超长文本
 */
@Composable
fun MarqueeText(
    text: AnnotatedString,
    style: TextStyle,
    color: Color,
    baseSpeedPxPerSec: Float = 100f,
    pauseMillis: Int = 0,
    maxWidth: Int? = null,
    endPauseMillis: Int = 300,
    enabled: Boolean = true,
) {
    if (LocalInspectionMode.current || !enabled) {
        Text(
            text = text,
            color = color,
            style = style,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = if (maxWidth != null) Modifier.widthIn(max = with(LocalDensity.current) { maxWidth.toDp() }) else Modifier,
        )
        return
    }

    val velocity = with(LocalDensity.current) { baseSpeedPxPerSec.toDp() }
    val marqueeModifier =
        Modifier
            .then(if (maxWidth != null) Modifier.widthIn(max = with(LocalDensity.current) { maxWidth.toDp() }) else Modifier)
            .basicMarquee(
                iterations = Int.MAX_VALUE,
                initialDelayMillis = pauseMillis.coerceAtLeast(0),
                repeatDelayMillis = endPauseMillis.coerceAtLeast(0),
                velocity = velocity,
            )
    Box(modifier = marqueeModifier) {
        Text(
            text = text,
            color = color,
            style = style,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Visible,
        )
    }
}
