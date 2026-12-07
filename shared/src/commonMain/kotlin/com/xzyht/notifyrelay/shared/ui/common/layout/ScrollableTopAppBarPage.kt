package com.xzyht.notifyrelay.shared.ui.common.layout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.xzyht.notifyrelay.shared.ui.common.glass.AppGlass
import com.xzyht.notifyrelay.shared.ui.common.glass.style
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 带滚动切换 TopAppBar 的公共页面容器
 * 参考 Miuix docs 大标题 TopAppBar 滚动行为示例：
 * 展开时显示大标题，内容滚动时自动切换为小标题
 * 内容区背景统一使用 colorScheme.background（与各页面一致），TopAppBar 保持默认 colorScheme.surface 形成色差
 */
@Composable
fun ScrollableTopAppBarPage(
    title: String,
    onBack: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val colorScheme = MiuixTheme.colorScheme

    Scaffold(
        containerColor = colorScheme.background,
        topBar = {
            if (AppGlass.LocalEnabled.current) {
                val appearance = AppGlass.LocalAppearance.current
                val isDark = colorScheme.background.luminance() < 0.5f
                GlassTopAppBar(
                    title = title,
                    largeTitle = title,
                    backdrop = AppGlass.LocalBackdrop.current,
                    style = appearance.style(isDark),
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        GlassIconButton(onClick = onBack, style = appearance.style(isDark)) {
                            Icon(
                                imageVector = MiuixIcons.Back,
                                contentDescription = "返回",
                            )
                        }
                    },
                )
            } else {
                TopAppBar(
                    title = title,
                    largeTitle = title,
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = MiuixIcons.Back,
                                contentDescription = "返回",
                            )
                        }
                    },
                    scrollBehavior = scrollBehavior,
                )
            }
        },
    ) { paddingValues ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(top = paddingValues.calculateTopPadding())
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
        ) {
            content(this)
        }
    }
}
