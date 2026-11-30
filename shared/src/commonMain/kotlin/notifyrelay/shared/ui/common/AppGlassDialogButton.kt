package notifyrelay.shared.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.basic.TextButton

/**
 * 弹窗操作按钮。
 *
 * 玻璃采样范围收敛到底栏，按钮不取样，一律使用 miuix 的 [TextButton]。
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
    TextButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
    )
}
