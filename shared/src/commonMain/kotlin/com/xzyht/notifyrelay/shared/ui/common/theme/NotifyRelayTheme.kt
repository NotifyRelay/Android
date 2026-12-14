package com.xzyht.notifyrelay.shared.ui.common.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

/** 应用主题容器。 */
@Composable
fun NotifyRelayTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) darkColorScheme() else lightColorScheme()
    MiuixTheme(colors = colorScheme, content = content)
}

/**
 * 应用组合根：主题作用域、系统栏回调与 Miuix Scaffold 的统一装配。
 *
 * [darkTheme] 决定主题明暗；[systemBars] 在主题内、Scaffold 外执行，接收当前明暗值，
 * 由平台注入系统栏设置。Scaffold 使用主题背景色；[contentInsets] 为 null 时不消费窗口 insets。
 *
 * @param darkTheme 当前是否为深色主题。
 * @param systemBars 系统栏设置；默认不执行。
 * @param contentInsets 传给 Scaffold 的窗口 insets；null 表示不消费窗口 insets。
 * @param content 页面内容，参数为 Scaffold 计算的内边距。
 */
@Composable
fun NotifyRelayAppRoot(
    darkTheme: Boolean,
    systemBars: @Composable (Boolean) -> Unit = {},
    contentInsets: WindowInsets? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    NotifyRelayTheme(darkTheme = darkTheme) {
        systemBars(darkTheme)
        Scaffold(
            containerColor = MiuixTheme.colorScheme.background,
            contentWindowInsets = contentInsets ?: WindowInsets(0, 0, 0, 0),
            content = content,
        )
    }
}
