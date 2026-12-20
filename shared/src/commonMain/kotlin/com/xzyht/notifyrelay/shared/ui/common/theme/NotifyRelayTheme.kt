package com.xzyht.notifyrelay.shared.ui.common.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.xzyht.notifyrelay.shared.platform.port.system.LocalThemePort
import com.xzyht.notifyrelay.shared.platform.port.system.ThemeBaseIndex
import com.xzyht.notifyrelay.shared.platform.port.system.ThemePort
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

/** 主题基准索引对应的明暗值；跟随系统时由 [systemDarkTheme] 决定。 */
fun isDarkTheme(
    index: Int,
    systemDarkTheme: Boolean,
): Boolean =
    when (index) {
        ThemeBaseIndex.LIGHT -> false
        ThemeBaseIndex.DARK -> true
        else -> systemDarkTheme
    }

/**
 * 读取主题端口并在设置变化时重组。
 *
 * [port] 为 null 时取 [LocalThemePort]；显式传值供尚未进入端口提供作用域的宿主使用。
 * 监听的注册与注销与组合生命周期绑定。
 */
@Composable
fun rememberThemeBaseIndex(port: ThemePort? = null): Int {
    val resolved = port ?: LocalThemePort.current
    var index by remember(resolved) { mutableIntStateOf(resolved.currentIndex()) }
    DisposableEffect(resolved) {
        val listener: (Int) -> Unit = { index = it }
        resolved.addListener(listener)
        onDispose { resolved.removeListener(listener) }
    }
    return index
}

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
 * 由平台注入系统栏设置。Scaffold 使用主题背景色；[contentInsets] 为 null 时沿用 Miuix Scaffold
 * 的默认窗口 insets，显式传 [WindowInsets] 时按该值消费。
 * [snackbarHost] 由宿主提供，用于承载平台提示。
 *
 * @param darkTheme 当前是否为深色主题。
 * @param systemBars 系统栏设置；默认不执行。
 * @param contentInsets 传给 Scaffold 的窗口 insets；null 表示使用 Miuix 默认值。
 * @param snackbarHost 提示宿主；默认不显示。
 * @param content 页面内容，参数为 Scaffold 计算的内边距。
 */
@Composable
fun NotifyRelayAppRoot(
    darkTheme: Boolean,
    systemBars: @Composable (Boolean) -> Unit = {},
    contentInsets: WindowInsets? = null,
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    NotifyRelayTheme(darkTheme = darkTheme) {
        systemBars(darkTheme)
        if (contentInsets == null) {
            Scaffold(
                containerColor = MiuixTheme.colorScheme.background,
                snackbarHost = snackbarHost,
                content = content,
            )
        } else {
            Scaffold(
                containerColor = MiuixTheme.colorScheme.background,
                contentWindowInsets = contentInsets,
                snackbarHost = snackbarHost,
                content = content,
            )
        }
    }
}
