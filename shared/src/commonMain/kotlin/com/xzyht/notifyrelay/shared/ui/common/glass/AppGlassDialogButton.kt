package com.xzyht.notifyrelay.shared.ui.common.glass

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 弹窗操作按钮的圆角，与 [GlassDialogButton] 的默认值一致。 */
private val DialogButtonCornerRadius = 16.dp

/**
 * 弹窗操作按钮。
 *
 * 玻璃开关开启且外层提供采样源时，按钮自身画 [glassPanel] 表面：背景模糊、材质颜色层、
 * 受光边缘描边与投影，参数取自 [AppGlass.LocalAppearance]。没有采样源时回落到
 * [GlassDialogButton] 的半透明填充；玻璃开关关闭时用普通 [TextButton]。
 *
 * 按钮在玻璃弹窗材质之上绘制，采样源必须是弹窗宿主分发的页面源，不能是弹窗自身。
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
    if (!AppGlass.LocalEnabled.current) {
        TextButton(
            text = text,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
        )
        return
    }
    val backdrop = AppGlass.LocalBackdrop.current
    if (backdrop == null) {
        GlassDialogButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            role = if (primary) GlassDialogButtonRole.Primary else GlassDialogButtonRole.Normal,
        ) {
            Text(text = text, style = MiuixTheme.textStyles.button)
        }
        return
    }
    val appearance = AppGlass.LocalAppearance.current
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val shape = GlassShape(DialogButtonCornerRadius)
    val glassModifier =
        modifier
            .glassPanel(
                backdrop = backdrop,
                shape = shape,
                style = appearance.style(isDark = isDark),
                alpha = if (enabled) 1f else 0.4f,
                material = appearance.material(dialog = primary),
                stroke = GlassEdgeStrokes.forTheme(isDark = isDark),
                shadow = GlassShadows.Low,
                shading = false,
            )
    GlassDialogButton(
        onClick = onClick,
        modifier = glassModifier,
        enabled = enabled,
        role = if (primary) GlassDialogButtonRole.Primary else GlassDialogButtonRole.Normal,
    ) {
        Text(text = text, style = MiuixTheme.textStyles.button)
    }
}
