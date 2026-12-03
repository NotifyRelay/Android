package notifyrelay.shared.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import notifyrelay.shared.ui.common.glass.AppGlass
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import top.yukonga.miuix.kmp.glass.GlassTabRow
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.springAnimateToPage

/**
 * 顶部页签 + 可左右滑动的分页容器。
 *
 * 外壳在所有使用处一致：背景、内边距、页签样式、滚动联动。差异只在每页的内容，
 * 因此页签标题与内容渲染由调用方给出。
 *
 * @param tabTitles 页签标题，顺序即页序。
 * @param requestedTab 外部请求切到的页下标；消费一次后置空。
 * @param content 按页下标渲染内容。
 */
@Composable
fun TabbedScreen(
    tabTitles: List<String>,
    requestedTab: androidx.compose.runtime.MutableState<Int?>? = null,
    content: @Composable (Int) -> Unit,
) {
    val leading = LocalTabRowLeading.current
    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0) { tabTitles.size }
    val pagerFling = PagerDefaults.flingBehavior(pagerState, snapAnimationSpec = PagerNavigationSpringSpec)
    val selectedTabIndex = pagerState.currentPage
    val colorScheme = MiuixTheme.colorScheme

    // 外部请求只在目标页存在时生效：页签集合可变（聊天测试页签可选），越界请求直接丢弃
    LaunchedEffect(requestedTab?.value, tabTitles.size) {
        val target = requestedTab?.value ?: return@LaunchedEffect
        if (target in tabTitles.indices && target != pagerState.currentPage) {
            pagerState.springAnimateToPage(target)
        }
        requestedTab.value = null
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(colorScheme.background)
                .padding(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            leading?.invoke()
            if (AppGlass.LocalEnabled.current) {
                GlassTabRow(
                    tabs = tabTitles,
                    selectedIndex = selectedTabIndex,
                    onSelect = { index ->
                        coroutineScope.launch {
                            pagerState.springAnimateToPage(index)
                        }
                    },
                    backdrop = AppGlass.LocalBackdrop.current,
                    modifier = Modifier.weight(1f),
                    colors = GlassTabRowDefaults.primaryColors(),
                )
            } else {
                TabRowWithContour(
                    tabs = tabTitles,
                    selectedTabIndex = selectedTabIndex,
                    onTabSelected = { index ->
                        coroutineScope.launch {
                            pagerState.springAnimateToPage(index)
                        }
                    },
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

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            flingBehavior = pagerFling,
            key = { it },
        ) { page ->
            content(page)
        }
    }
}
