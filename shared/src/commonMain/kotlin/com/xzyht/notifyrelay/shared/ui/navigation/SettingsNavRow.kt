package com.xzyht.notifyrelay.shared.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.nav.transition.navTransitionSource
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 设置页中的一条「进入子页」行，其后跟一条分隔线。
 *
 * 每一行都是「可点的 ArrowPreference + 绑定目标路由的导航动效 + 分隔线」三件套：
 * 动效必须绑定同一条路由，漏绑会让展开方向与目标页不符，写错路由则动效指向别处。
 * 这段契约收在这里，各设置页只声明文案与目标。
 *
 * @param title 行标题。
 * @param summary 行摘要。
 * @param route 点击后进入的路由，同时用于绑定导航动效。
 * @param navigator 承载返回栈的导航器。
 * @param rowPadding 行的横向内边距。
 * @param dividerPadding 分隔线的横向内边距。
 * @param showDivider 是否跟分隔线；列表末行传 false。
 */
@Composable
fun SettingsNavRow(
    title: String,
    summary: String,
    route: Route,
    navigator: Navigator,
    rowPadding: Dp = 16.dp,
    dividerPadding: Dp = 32.dp,
    showDivider: Boolean = true,
) {
    ArrowPreference(
        title = title,
        summary = summary,
        onClick = { navigator.push(route) },
        modifier =
            Modifier
                .padding(horizontal = rowPadding)
                .navTransitionSource(
                    route,
                    containerColor = MiuixTheme.colorScheme.surfaceContainer,
                    cornerRadius = 0.dp,
                ),
    )
    if (showDivider) HorizontalDivider(modifier = Modifier.padding(horizontal = dividerPadding))
}
