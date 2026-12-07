package com.xzyht.notifyrelay.shared.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavEntryBuilder
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 应用导航容器：背景、返回栈与系统返回手势的一致处理。
 *
 * 两端导航图的差异只有外层容器（Android 直接铺满，桌面要扣掉 Scaffold 的 padding），
 * 因此把容器修饰符留给调用方，其余骨架在此统一。
 *
 * 返回只在这一层判定：栈深大于 1 才回退，停在根路由时不做处理——后续由系统承担
 * （Android 结束 Activity，桌面端无系统返回，等同于不响应）。
 *
 * 本层不建立玻璃采样层：玻璃采样范围收敛到底栏，采样源由底栏宿主显式传入。
 * 页面内容与浮层都不取样，避免被录制的子树在同一次绘制里读取自身。
 *
 * 导航动效取 [NavTransitions.Expansion]：绑定 navTransitionSource 的组件展开为目标页，
 * 未绑定的路由回落到默认的横向滑动。展开的移动帧圆角由 [NavDisplayEffects.cornerClipRadius]
 * 供给（此处取设备屏幕圆角），展开页身后露出的区域由 backdropColor 补齐。
 *
 * @param navigator 当前导航器。
 * @param modifier 外层容器的修饰符；调用方在此叠加自身的布局约束。
 * @param cornerClipRadius 转场圆角；分栏等非屏幕边缘布局传入 `0.dp`。
 * @param content 各路由的 `entry<T> { ... }` 注册。
 */
@Composable
fun AppNavDisplay(
    navigator: Navigator,
    modifier: Modifier = Modifier,
    cornerClipRadius: Dp = rememberNavSystemCornerRadius(),
    content: NavEntryBuilder.() -> Unit,
) {
    val background = MiuixTheme.colorScheme.background
    NavDisplay(
        backStack = navigator.backStack,
        modifier = modifier.background(background),
        onBack = {
            if (navigator.backStackSize() > 1) {
                navigator.pop()
            }
        },
        transition = NavTransitions.Expansion,
        effects =
            NavDisplayEffects(
                cornerClipRadius = cornerClipRadius,
                backdropColor = background,
                blockInputDuringTransition = true,
            ),
        content = content,
    )
}
