package com.xzyht.notifyrelay.shared.ui.common.glass

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.byValue
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 页面输入框。
 *
 * 玻璃开关开启时用 [GlassTextField] 的半透明容器，关闭时用普通 [TextField]。本输入框不取景：
 * 它画在页面内容流里，而页面内容正是采样源的录制对象，页内表面读该源会让同一次绘制既写图层
 * 又读图层（桌面端栈溢出退出、Android 端 RenderThread 收到 SIGSEGV）。玻璃观感由它所在的玻璃
 * 表面提供。
 *
 * @param state 输入状态；由调用方持有以便读取当前文本。
 * @param modifier 应用于输入框的修饰符。
 * @param label 输入框标签；未输入时作为占位显示。
 * @param enabled 是否可输入。
 * @param readOnly 是否只读。
 * @param singleLine 是否单行。
 * @param inputTransformation 只作用于用户输入的输入变换；null 表示不过滤。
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
    inputTransformation: InputTransformation? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.Default
    if (AppGlass.LocalEnabled.current) {
        GlassTextField(
            state = state,
            modifier = modifier,
            label = label,
            useLabelAsPlaceholder = true,
            enabled = enabled,
            readOnly = readOnly,
            inputTransformation = inputTransformation,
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
            inputTransformation = inputTransformation,
            keyboardOptions = keyboardOptions,
            lineLimits = lineLimits,
            colors = TextFieldDefaults.textFieldColors(backgroundColor = MiuixTheme.colorScheme.surfaceContainerHighest),
            textStyle = MiuixTheme.textStyles.main.copy(color = MiuixTheme.colorScheme.onSurfaceContainerHighest),
        )
    }
}

/**
 * 由外部文本持有的输入状态。
 *
 * 外部文本变化时写回输入框并把光标置于末尾；用户输入时经 [onValueChange] 回报。
 * 已回报的文本不再回报，外部回写也不再回落，避免两者互触发导致光标跳动。
 *
 * @param value 当前文本；外部来源变化时同步进输入框。
 * @param onValueChange 用户输入变化回调。
 */
@Composable
fun rememberAppTextFieldState(
    value: String,
    onValueChange: (String) -> Unit = {},
): TextFieldState {
    val state = rememberTextFieldState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    var reported by remember { mutableStateOf(value) }
    LaunchedEffect(value) {
        if (state.text.toString() != value) {
            reported = value
            state.setTextAndPlaceCursorAtEnd(value)
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { text ->
            if (text != reported) {
                reported = text
                currentOnValueChange(text)
            }
        }
    }
    return state
}

/**
 * 由过滤函数构造的输入变换。
 *
 * 只作用于用户输入（键入、粘贴、无障碍写入）；[TextFieldState] 的程序化写入不经过它。
 *
 * @param filter 输入过滤，返回保留下来的文本。
 */
fun appInputTransformation(filter: (String) -> String): InputTransformation = InputTransformation.byValue { _, proposed -> filter(proposed.toString()) }

/** 只保留数字的输入变换。 */
fun appDigitInputTransformation(): InputTransformation = appInputTransformation { text -> text.filter(Char::isDigit) }
