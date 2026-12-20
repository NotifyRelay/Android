package com.xzyht.notifyrelay.superislandui.island.render

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.isUnspecified
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text

/**
 * 自动适应文本组件
 * 当文本过长时，自动缩小字体大小，直到达到最小字体大小后换行
 *
 * @param text 要显示的文本内容
 * @param style 文本样式
 * @param color 文本颜色
 * @param minTextSize 最小字体大小，单位为sp，默认10f
 */
@Composable
fun AutoFitText(
    text: String,
    style: TextStyle,
    color: Color,
    minTextSize: Float = 10f,
) {
    val initialSize = if (style.fontSize.isUnspecified) 14.sp else style.fontSize
    var currentSize by remember { mutableStateOf(initialSize) }
    var enableWrap by remember { mutableStateOf(false) }

    Text(
        text = text,
        color = color,
        style = style.copy(fontSize = currentSize),
        maxLines = if (enableWrap) Int.MAX_VALUE else 1,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { layout: TextLayoutResult ->
            if (!enableWrap && layout.hasVisualOverflow) {
                val newSizeSp = (currentSize.value * 0.92f)
                if (newSizeSp <= minTextSize) {
                    enableWrap = true
                } else {
                    currentSize = newSizeSp.sp
                }
            }
        },
    )
}
