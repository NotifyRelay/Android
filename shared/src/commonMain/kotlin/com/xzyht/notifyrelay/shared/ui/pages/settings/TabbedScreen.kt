package com.xzyht.notifyrelay.shared.ui.pages.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.shared.ui.common.glass.AppGlass
import com.xzyht.notifyrelay.shared.ui.common.glass.rememberAppGlassBackdrop
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.springAnimateToPage

/**
 * 顶部页签 + 可左右滑动的分页容器。
 *
 * 外壳在所有使用处一致：背景、内边距、页签样式、滚动联动。差异只在每页的内容，
 * 因此页签标题与内容渲染由调用方给出。
 *
 * 页签栏浮在分页内容之上：分页内容是采样录制层，页签栏作为其兄弟节点读取同一源取景。
 * 录制层只含分页内容，页签栏不在其中，避免自采样。
 *
 * 本组件恒自建独立采样源，不复用页面宿主的源：页签栏浮在宿主录制层之内，读宿主源会让那次绘制
 * 同时写、读同一图层。宿主源仍向本页子树分发，供页内弹窗读取。
 *
 * @param tabTitles 页签标题，顺序即页序。
 * @param requestedTab 外部请求切到的页下标；消费一次后置空。
 * @param onCurrentPageChange 当前页下标变化时的回调。
 * @param content 按页下标渲染内容。
 */
@Composable
fun TabbedScreen(
    tabTitles: List<String>,
    requestedTab: MutableState<Int?>? = null,
    onCurrentPageChange: (Int) -> Unit = {},
    content: @Composable (Int) -> Unit,
) {
    val leading = LocalTabRowLeading.current
    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0) { tabTitles.size }
    val pagerFling = PagerDefaults.flingBehavior(pagerState, snapAnimationSpec = PagerNavigationSpringSpec)
    val selectedTabIndex = pagerState.currentPage
    LaunchedEffect(selectedTabIndex) {
        onCurrentPageChange(selectedTabIndex)
    }
    val colorScheme = MiuixTheme.colorScheme
    val density = LocalDensity.current

    // 外部请求只在目标页存在时生效：页签集合可变（聊天测试页签可选），越界请求直接丢弃
    LaunchedEffect(requestedTab?.value, tabTitles.size) {
        val target = requestedTab?.value ?: return@LaunchedEffect
        if (target in tabTitles.indices && target != pagerState.currentPage) {
            pagerState.springAnimateToPage(target)
        }
        requestedTab.value = null
    }

    // 玻璃页签栏要求 backdrop 非空：本组件自建并录制分页内容。背景色随录制一同落盘，
    // 采样区域保持不透明。
    val tabBackdrop = rememberAppGlassBackdrop(AppGlass.LocalEnabled.current, backgroundColor = colorScheme.background)
    // 页签栏读自己的采样源；它若落在自己的录制层内（自采样）则不取景，回落普通形态。
    val effectiveTabBackdrop = AppGlass.resolveBackdrop(tabBackdrop)
    // 页签栏实测高度：分页内容按此高度下移，页签栏浮在内容之上。
    var tabBarHeight by remember { mutableIntStateOf(0) }
    val tabBarPadding = with(density) { tabBarHeight.toDp() }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(colorScheme.background)
                .padding(12.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 录制层：只含分页内容。页签栏不在此层内，读取 tabBackdrop 取景。
            val outerRecording = AppGlass.LocalRecordingBackdrops.current
            val tabRecording = if (tabBackdrop != null) outerRecording + tabBackdrop else outerRecording
            CompositionLocalProvider(AppGlass.LocalRecordingBackdrops provides tabRecording) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .then(if (tabBackdrop != null) Modifier.layerBackdrop(tabBackdrop) else Modifier),
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        flingBehavior = pagerFling,
                        key = { it },
                    ) { page ->
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .padding(top = tabBarPadding),
                        ) {
                            content(page)
                        }
                    }
                }
            }

            // 页签栏：录制层的兄弟节点，浮在分页内容之上并对其取景。
            Row(
                modifier =
                    Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .onSizeChanged { tabBarHeight = it.height },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                leading?.invoke()
                // 页签选中：两形态共用同一动作，切页走弹簧动画
                val selectTab: (Int) -> Unit = { index ->
                    coroutineScope.launch {
                        pagerState.springAnimateToPage(index)
                    }
                }
                if (AppGlass.LocalEnabled.current && effectiveTabBackdrop != null) {
                    // 相连轨道与滑动指示器形态，与普通形态的 TabRowWithContour 对应。
                    GlassSegmentedTabRow(
                        tabs = tabTitles,
                        selectedIndex = selectedTabIndex,
                        onSelect = selectTab,
                        backdrop = effectiveTabBackdrop,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    TabRowWithContour(
                        tabs = tabTitles,
                        selectedTabIndex = selectedTabIndex,
                        onTabSelected = selectTab,
                        modifier = Modifier.weight(1f),
                        colors =
                            TabRowDefaults.tabRowColors(
                                backgroundColor = colorScheme.surface,
                                contentColor = colorScheme.onSurface,
                                selectedBackgroundColor = colorScheme.primary,
                                selectedContentColor = colorScheme.onPrimary,
                            ),
                        minWidth = 100.dp,
                        height = 48.dp,
                        cornerRadius = 16.dp,
                    )
                }
            }
        }
    }
}
