package notifyrelay.shared.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole

/**
 * 按玻璃开关分流的弹窗操作按钮。
 *
 * 宿主提供了采样源（玻璃渲染开启）时用 [GlassDialogButton]，否则用 miuix 的 TextButton。
 * 两者语义一致：点击回调、启用态与主要/次要层级。
 *
 * @param text 按钮文字。
 * @param onClick 点击回调。
 * @param modifier 应用于按钮的修饰符。
 * @param enabled 是否可点击。
 * @param primary 是否为主要操作。
 * @param content 按钮内容；为 null 时按 [text] 渲染文字。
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
    val backdrop = LocalGlassBackdrop.current
    if (backdrop != null) {
        GlassDialogButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            role = if (primary) GlassDialogButtonRole.Primary else GlassDialogButtonRole.Normal,
        ) {
            if (content != null) {
                content()
            } else {
                top.yukonga.miuix.kmp.basic.Text(
                    text = text,
                    style = top.yukonga.miuix.kmp.theme.MiuixTheme.textStyles.button,
                )
            }
        }
        return
    }

    top.yukonga.miuix.kmp.basic.TextButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
    )
}
