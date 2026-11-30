package notifyrelay.shared.ui.common

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 页面输入框。
 *
 * 玻璃开关开启时用 [GlassTextField] 的半透明容器，关闭时用普通 [TextField]；
 * [GlassTextField] 不对自身取景，可放在被录制的页面子树里而不触发递归。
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
    if (AppGlass.Enabled.current) {
        GlassTextField(
            state = state,
            modifier = modifier,
            label = label,
            useLabelAsPlaceholder = true,
            enabled = enabled,
            readOnly = readOnly,
            keyboardOptions = keyboardOptions,
            lineLimits = lineLimits,
        )
    } else {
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
}
