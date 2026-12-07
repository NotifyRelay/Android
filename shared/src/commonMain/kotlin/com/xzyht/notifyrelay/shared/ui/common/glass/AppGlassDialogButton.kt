package com.xzyht.notifyrelay.shared.ui.common.glass

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 弹窗操作按钮。
 *
 * 玻璃开关开启时用 [GlassDialogButton]，它在玻璃弹窗材质之上绘制，不单独取样；
 * 关闭时用普通 [TextButton]。
 *
 * @param text 按钮文字。
 * @param onClick 点击回调。
 * @param modifier 应用于按钮的修饰符。
 * @param enabled 是否可点击。
 * @param primary 是否为主要操作。
 * @param content 按钮内容；为 null 时按 [text] 渲染文字（仅普通形态使用）。
 */
@Composable
fun AppDialogButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    content: (@Composable () -> Unit)? = null,
) {
    if (AppGlass.LocalEnabled.current) {
        GlassDialogButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            role = if (primary) GlassDialogButtonRole.Primary else GlassDialogButtonRole.Normal,
        ) {
            Text(text = text, style = MiuixTheme.textStyles.button)
        }
    } else {
        TextButton(
            text = text,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
        )
    }
}
