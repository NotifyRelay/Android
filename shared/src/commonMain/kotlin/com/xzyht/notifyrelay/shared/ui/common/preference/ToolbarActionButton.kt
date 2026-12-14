package com.xzyht.notifyrelay.shared.ui.common.preference

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonColors
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.SwitchDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 工具栏按钮内、落在主色胶囊之上的文字色。 */
@Composable
private fun toolbarContentColor(): Color = MiuixTheme.colorScheme.onPrimary

/** 工具栏里没有主色底衬的文字色；开关的轨道就是主色，白色标签会与它混在一起。 */
@Composable
private fun toolbarLabelColor(): Color = MiuixTheme.colorScheme.primary

/**
 * 悬浮工具栏里的单次操作按钮。
 *
 * 与 [DoubleClickConfirmButton] 同尺寸、同内边距与同前景色，放进同一行时高度与着色一致。
 *
 * @param text 按钮文本。
 * @param onClick 点击回调。
 * @param modifier 修饰符。
 * @param colors 按钮配色。
 */
@Composable
fun ToolbarActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    colors: ButtonColors = ButtonDefaults.buttonColorsPrimary(),
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        colors = colors,
    ) {
        Text(
            text = text,
            color = toolbarContentColor(),
            style = MiuixTheme.textStyles.body2,
        )
    }
}

/**
 * 悬浮工具栏里的开关项：左侧标签加右侧开关。
 *
 * 标签用 primary：开关轨道本身就是主色，标签若也用白字会与轨道混在一起。
 * 开关是 [Role.Switch]，点标签或拖滑块都会切换。
 *
 * @param text 标签文本。
 * @param checked 当前是否开启。
 * @param onCheckedChange 切换回调；为 null 时禁用。
 * @param modifier 修饰符。
 */
@Composable
fun ToolbarSwitchItem(
    text: String,
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
                .semantics { role = Role.Switch },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = toolbarLabelColor(),
            style = MiuixTheme.textStyles.body2,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.switchColors(),
            enabled = onCheckedChange != null,
        )
    }
}
