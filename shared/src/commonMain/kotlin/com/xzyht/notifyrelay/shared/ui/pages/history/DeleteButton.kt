package com.xzyht.notifyrelay.shared.ui.pages.history

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Delete
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 侧滑露出的动作按钮。
 *
 * 默认外观与语义为「删除」；取消传输等同类动作复用同一按钮，只换图标与配色。
 *
 * @param onClick 点击回调。
 * @param modifier 外层修饰符。
 * @param icon 按钮图标。
 * @param contentDescription 无障碍描述。
 * @param color 按钮底色。
 */
@Composable
fun DeleteButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    icon: ImageVector = MiuixIcons.Delete,
    contentDescription: String = "删除",
    color: Color = MiuixTheme.colorScheme.error,
) {
    IconButton(
        onClick = { onClick() },
        modifier =
            modifier
                .fillMaxHeight()
                .width(80.dp),
        backgroundColor = color,
        cornerRadius = 8.dp,
        minHeight = 40.dp,
        minWidth = 80.dp,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(24.dp),
        )
    }
}
