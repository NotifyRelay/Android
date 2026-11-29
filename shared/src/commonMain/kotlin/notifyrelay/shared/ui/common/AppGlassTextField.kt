package notifyrelay.shared.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.glass.GlassTextFieldDefaults
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 按玻璃开关分流的输入框。
 *
 * 宿主提供了采样源（玻璃渲染开启）时输入框自身是玻璃表面：以页面采样源为背景做模糊，
 * 叠加材质颜色层与受光边缘，文字、光标与浮动标签绘在表面之上。否则用 miuix 的 [TextField]。
 *
 * 材质取 [GlassMaterials.puredThinGlass]（20dp 模糊），关闭折射与投影：输入框在表单里成组出现，
 * 每个实例一次采样。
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
    val backdrop = LocalGlassBackdrop.current
    if (backdrop != null) {
        val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
        val glassModifier =
            rememberGlassSurface(
                backdrop = backdrop,
                shape = remember { GlassShape(GlassTextFieldDefaults.CornerRadius) },
                material = GlassMaterials.puredThinGlass(isDark),
                isDark = isDark,
                shadow = GlassSurfaceShadow.None,
            )
        Box(modifier = modifier.fillMaxWidth().then(glassModifier)) {
            TextField(
                state = state,
                modifier = Modifier.fillMaxWidth(),
                label = label,
                useLabelAsPlaceholder = true,
                enabled = enabled,
                readOnly = readOnly,
                keyboardOptions = keyboardOptions,
                lineLimits = lineLimits,
                // 背景与描边由玻璃表面提供，输入框自身只保留文字与聚焦态
                colors = GlassTextFieldDefaults.textFieldColors(backgroundColor = Color.Transparent),
                textStyle = MiuixTheme.textStyles.main.copy(color = MiuixTheme.colorScheme.onSurface),
            )
        }
        return
    }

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
