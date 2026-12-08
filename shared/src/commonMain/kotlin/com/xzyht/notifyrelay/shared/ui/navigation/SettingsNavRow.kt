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
 * 设置列表中的一条「进入下一级」行，其后跟一条分隔线。
 *
 * 每一行都是「可点的 ArrowPreference + 分隔线」两件套，缩进与分隔线长度属于列表自身的
 * 排版契约，由本组件持有。设置主页与引导页的基础设置总览是同一套列表，只是目标动作不同：
 * 前者推入路由并绑定转场动效，后者推进引导分页。
 *
 * @param title 行标题。
 * @param summary 行摘要。
 * @param onClick 点击动作。
 * @param transitionRoute 绑定转场动效的路由；为 null 时不绑动效（无导航栈的场景）。
 * @param rowPadding 行的横向内边距。
 * @param dividerPadding 分隔线的横向内边距。
 * @param showDivider 是否跟分隔线；列表末行传 false。
 */
@Composable
fun SettingsNavRow(
    title: String,
    summary: String,
    onClick: () -> Unit,
    transitionRoute: Route? = null,
    rowPadding: Dp = 16.dp,
    dividerPadding: Dp = 32.dp,
    showDivider: Boolean = true,
) {
    ArrowPreference(
        title = title,
        summary = summary,
        onClick = onClick,
        modifier =
            Modifier
                .padding(horizontal = rowPadding)
                .then(
                    if (transitionRoute != null) {
                        Modifier.navTransitionSource(
                            transitionRoute,
                            containerColor = MiuixTheme.colorScheme.surfaceContainer,
                            cornerRadius = 0.dp,
                        )
                    } else {
                        Modifier
                    },
                ),
    )
    if (showDivider) HorizontalDivider(modifier = Modifier.padding(horizontal = dividerPadding))
}
