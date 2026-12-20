package com.xzyht.notifyrelay.shared.ui.common.glass

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.glass.GlassSearchOverlay
import top.yukonga.miuix.kmp.glass.GlassSearchOverlayDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 搜索结果内容距浮层顶部的留白：搜索栏高度、上下内边距与栏下间距之和。 */
private val SearchContentTopPadding = GlassSearchOverlayDefaults.BarHeight + GlassSearchOverlayDefaults.VerticalPadding * 2 + 12.dp

/**
 * 全屏玻璃搜索浮层。
 *
 * 玻璃形态委托给 miuix 的 [GlassSearchOverlay]：渐进模糊头部、玻璃胶囊输入框与取消按钮由上游绘制，
 * 样式与材质取 [AppGlass.LocalAppearance]。查询串由浮层内部持有并在每次展开状态变化时清空，
 * 结果内容通过 [content] 接收当前查询串。
 *
 * 顶部安全区由宿主页面处理，浮层不再叠加状态栏内边距，覆盖宿主页面内容区。
 * 玻璃渲染关闭时 [GlassSearchOverlay] 的模糊参数传 false，输入框与取消按钮按不透明回落绘制。
 *
 * @param expanded 浮层是否展开。
 * @param onDismissRequest 点击取消、返回或 Escape 时请求收起。
 * @param label 输入框占位文案。
 * @param modifier 作用于浮层根容器。
 * @param scrollOffset 结果列表滚动偏移（像素），用于驱动头部渐进模糊渐显。
 * @param content 搜索结果内容，参数为当前查询串。
 */
@Composable
fun AppSearchOverlay(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    scrollOffset: () -> Float = { 0f },
    content: @Composable ColumnScope.(String) -> Unit,
) {
    val appearance = AppGlass.LocalAppearance.current
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    GlassSearchOverlay(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        label = label,
        scrollOffset = scrollOffset,
        topInsets = WindowInsets(0, 0, 0, 0),
        blurEnabled = AppGlass.LocalEnabled.current,
        style = appearance.style(isDark),
        material = appearance.material(),
    ) { query ->
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = SearchContentTopPadding),
        ) {
            content(query)
        }
    }
}
