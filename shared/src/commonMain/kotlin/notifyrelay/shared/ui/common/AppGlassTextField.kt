package notifyrelay.shared.ui.common

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 页面输入框。
 *
 * 输入框位于页面内容之中，玻璃采样范围收敛到底栏后输入框不取样，一律使用 miuix 的
 * [TextField] 实心填充；被录制的子树里再叠加取景层会让同一次绘制读取自身。
 *
 * @param state 输入状态；由调用方持有以便读取当前文本。
 * @param modifier 应用于输入框的修饰符。
 * @param label 输入框标签；未输入时作为占位显示。
 * @param enabled 是否可输入。
 * @param readOnly 是否只读。
 * @param singleLine 是否单行。
 * @param keyboardOptions 键盘与输入法选项。
 */
@Composable
fun AppTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    label: String = "",
    enabled: Boolean = true,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.Default
    TextField(
        state = state,
        modifier = modifier,
        label = label,
        useLabelAsPlaceholder = true,
        enabled = enabled,
        readOnly = readOnly,
        keyboardOptions = keyboardOptions,
        lineLimits = lineLimits,
        colors = TextFieldDefaults.textFieldColors(backgroundColor = MiuixTheme.colorScheme.surfaceContainerHighest),
        textStyle = MiuixTheme.textStyles.main.copy(color = MiuixTheme.colorScheme.onSurfaceContainerHighest),
    )
}
