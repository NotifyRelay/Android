package notifyrelay.shared.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonDefaults
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixIndication

/**
 * 按玻璃开关分流的弹窗操作按钮。
 *
 * 宿主提供了采样源（玻璃渲染开启）时按钮自身是玻璃表面：以页面采样源为背景做模糊，
 * 叠加材质颜色层、受光边缘与投影，文字绘在表面之上。否则用 miuix 的 [TextButton]。
 *
 * 主要操作在玻璃表面上再叠一层主题主色，次要操作保持玻璃本色。
 *
 * 材质取 [GlassMaterials.puredThinGlass]（20dp 模糊），关闭折射：弹窗底部并排两到三个按钮，
 * 每个实例一次采样。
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
        val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
        val cornerRadius = GlassDialogButtonDefaults.CornerRadius
        val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
        val glassModifier =
            rememberGlassSurface(
                backdrop = backdrop,
                shape = remember(cornerRadius) { GlassShape(cornerRadius) },
                material = GlassMaterials.puredThinGlass(isDark),
                isDark = isDark,
            )
        val contentColor = if (primary) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onBackground
        val pressedColor = MiuixTheme.colorScheme.onBackground.copy(alpha = if (isDark) 36f / 255f else 31f / 255f)
        Row(
            modifier =
                modifier
                    .then(glassModifier)
                    .clip(shape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication =
                            remember(pressedColor) {
                                MiuixIndication(color = pressedColor.copy(alpha = 1f), pressAlpha = pressedColor.alpha)
                            },
                        enabled = enabled,
                        role = Role.Button,
                        onClick = onClick,
                    ).defaultMinSize(minWidth = 0.dp, minHeight = GlassDialogButtonDefaults.MinHeight)
                    .padding(GlassDialogButtonDefaults.InsideMargin),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (content != null) {
                content()
            } else {
                Text(
                    text = text,
                    style = MiuixTheme.textStyles.button,
                    color = if (enabled) contentColor else contentColor.copy(alpha = 0.38f),
                )
            }
        }
        return
    }

    TextButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
    )
}
