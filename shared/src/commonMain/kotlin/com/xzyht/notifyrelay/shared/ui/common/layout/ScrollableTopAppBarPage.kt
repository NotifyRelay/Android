package com.xzyht.notifyrelay.shared.ui.common.layout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.shared.ui.common.glass.AppGlass
import com.xzyht.notifyrelay.shared.ui.common.glass.AppGlassSource
import com.xzyht.notifyrelay.shared.ui.common.glass.rememberAppGlassBackdrop
import com.xzyht.notifyrelay.shared.ui.common.glass.rememberGlassAppearance
import com.xzyht.notifyrelay.shared.ui.common.glass.style
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 本页顶栏占用的高度，供内容的滚动容器加到 `contentPadding`。
 *
 * 内边距必须交给滚动容器而不是外层容器：加在外层会把内容裁在顶栏下方，列表再也滚不进
 * 顶栏背后，顶栏取景只能拿到页面底色。
 */
val LocalScrollableTopAppBarInset = compositionLocalOf { 0.dp }

/** 读取 [LocalScrollableTopAppBarInset]；供滚动容器直接加到自己的 contentPadding。 */
@Composable
fun topAppBarScrollInset(): Dp = LocalScrollableTopAppBarInset.current

/**
 * 带滚动切换 TopAppBar 的公共页面容器
 * 参考 Miuix docs 大标题 TopAppBar 滚动行为示例：
 * 展开时显示大标题，内容滚动时自动切换为小标题
 * 内容区背景统一使用 colorScheme.background（与各页面一致），TopAppBar 保持默认 colorScheme.surface 形成色差
 *
 * 玻璃开关打开时本页自建采样源：录制层铺满整页并含顶栏所在区域，正文从顶栏下方开始排版，
 * 顶栏因此能取到其身后被滚动经过的内容。采样源同时下发给本页子树，弹窗读同一源。
 *
 * 内容容器本身不加内边距：需要让内容从顶栏下方开始的滚动容器读 [LocalScrollableTopAppBarInset]，
 * 把该值加到自己的 `contentPadding` 上。
 */
@Composable
fun ScrollableTopAppBarPage(
    title: String,
    onBack: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val colorScheme = MiuixTheme.colorScheme
    val enabled = AppGlass.LocalEnabled.current
    val pageBackdrop = rememberAppGlassBackdrop(enabled, backgroundColor = colorScheme.background)
    val barBackdrop = AppGlass.resolveBackdrop(pageBackdrop)
    val appearance = rememberGlassAppearance()
    var topInset = 0.dp

    Scaffold(
        containerColor = colorScheme.background,
        topBar = {
            if (enabled) {
                val isDark = colorScheme.background.luminance() < 0.5f
                GlassTopAppBar(
                    title = title,
                    largeTitle = title,
                    backdrop = barBackdrop,
                    // 顶栏本体取景：不开渐进模糊时顶栏只剩圆角按钮取样，条带本身不绘制。
                    progressiveBlur = barBackdrop != null,
                    // 条带只出模糊、不叠表面色；悬停增量由按钮材质承担。
                    bandBrush = SolidColor(Color.Transparent),
                    bandOverhang = 0.dp,
                    style = appearance.style(isDark),
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        GlassIconButton(onClick = onBack, style = appearance.style(isDark)) {
                            Symbol(
                                symbol = MiuixIcons.Symbol.Back,
                                contentDescription = "返回",
                                tint = LocalContentColor.current,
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
                            Symbol(
                                symbol = MiuixIcons.Symbol.Back,
                                contentDescription = "返回",
                                tint = LocalContentColor.current,
                            )
                        }
                    },
                    scrollBehavior = scrollBehavior,
                )
            }
        },
    ) { paddingValues ->
        topInset = paddingValues.calculateTopPadding()
        CompositionLocalProvider(
            AppGlass.LocalBackdrop provides pageBackdrop,
            LocalScrollableTopAppBarInset provides topInset,
        ) {
            // 录制层铺满整页：顶栏与正文同在其中，顶栏才能取到身后被滚动经过的内容。
            AppGlassSource(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    content(this)
                }
            }
        }
    }
}
