package notifyrelay.shared.ui.screen

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import notifyrelay.shared.ui.common.AppGlass
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.GlassNavigationRailState
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.glass.Community
import top.yukonga.miuix.kmp.icon.glass.SettingsOutline
import top.yukonga.miuix.kmp.icon.glass.Tune
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 底栏为内容让出的高度。
 *
 * 底栏悬浮在内容之上、不占布局高度，因此列表末尾要与它等高留白，否则最后一条被遮住；
 * 页面内悬浮操作按钮的抬升取同一值，两者相对底栏的位置才一致。
 */
val BottomBarClearance = 72.dp

/** 一级导航的三个目的地，索引即页下标。 */
private val MAIN_NAV_ITEMS =
    listOf(
        Triple("历史", MiuixIcons.Glass.Community, 0),
        Triple("设备互联与增强", MiuixIcons.Glass.SettingsOutline, 1),
        Triple("设置", MiuixIcons.Glass.Tune, 2),
    )

/** 左侧 NavigationRail 的宽度。 */
private val RailWidth = 72.dp

/** 侧栏选中底衬的不透明度：主色在此透明度下深浅两套主题都能与侧栏底色分开。 */
private val RailSelectedAlpha = 0.12f

/** 侧栏条目相对栏宽的内缩，按压反馈不贴到栏边。 */
private val RailItemInset = 8.dp

/** 侧栏条目按压反馈的圆角，与选中底衬的圆角一致。 */
private val RailItemCornerRadius = 16.dp

/**
 * 主界面悬浮底栏（玻璃形态，始终启用）。
 *
 * 底栏悬浮在内容之上并自带窗口 insets 处理，因此不占用内容的布局高度。
 * [backdrop] 由调用方传入该页内容的采样源，缺失时组件回落到不透明填充。
 *
 * @param selectedTab 当前选中页索引，点击后立即更新以让底栏动画与切页同步开始。
 * @param onSelect 选中某页时回调，参数为目标页索引。
 * @param backdrop 底栏的玻璃采样源。
 */
@Composable
internal fun MainBottomBar(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop?,
) {
    if (AppGlass.Enabled.current) {
        GlassNavigationBar(
            items = MAIN_NAV_ITEMS.map { (label, icon, _) -> GlassNavigationItem(icon = icon, label = label) },
            selectedIndex = selectedTab,
            onSelect = onSelect,
            backdrop = backdrop,
        )
    } else {
        NavigationBar {
            MAIN_NAV_ITEMS.forEach { (label, icon, index) ->
                NavigationBarItem(
                    selected = selectedTab == index,
                    onClick = { onSelect(index) },
                    icon = icon,
                    label = label,
                )
            }
        }
    }
}

/**
 * 横屏左侧导航侧栏（固定窄条形态）。
 *
 * 选中底衬的颜色取 MiuixTheme 的 surfaceContainerHigh 角色；此处在局部覆盖该角色为主色淡染，
 * 作用范围只到侧栏，页面其余部分沿用主题值。按压反馈与无障碍语义由 NavigationRailItem 提供。
 *
 * @param selectedTab 当前选中页索引。
 * @param onSelect 选中某页时回调，参数为目标页索引。
 */
@Composable
internal fun MainRail(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
) {
    val colorScheme = MiuixTheme.colorScheme
    if (AppGlass.Enabled.current) {
        val railState: GlassNavigationRailState = rememberGlassNavigationRailState(initialExpanded = false)
        GlassNavigationRail(
            items = MAIN_NAV_ITEMS.map { (label, icon, _) -> GlassNavigationItem(icon = icon, label = label) },
            selectedIndex = selectedTab,
            onSelect = onSelect,
            backdrop = AppGlass.Backdrop.current,
            state = railState,
            showToggle = false,
            modifier = Modifier.fillMaxHeight(),
            defaultWindowInsetsPadding = false,
            expandedWidth = RailWidth,
        )
        return
    }
    MiuixTheme(
        colors =
            colorScheme.copy(
                surfaceContainerHigh = colorScheme.primary.copy(alpha = RailSelectedAlpha),
            ),
    ) {
        NavigationRail(
            expanded = false,
            modifier = Modifier.fillMaxHeight(),
            color = colorScheme.background,
            showDivider = true,
            defaultWindowInsetsPadding = false,
            minWidth = RailWidth,
            expandedWidth = RailWidth,
        ) {
            MAIN_NAV_ITEMS.forEach { (label, icon, index) ->
                NavigationRailItem(
                    selected = selectedTab == index,
                    onClick = { onSelect(index) },
                    icon = icon,
                    label = label,
                    // 按压与聚焦的反馈由主题的 Indication 画成一层矩形覆盖。
                    // 在条目上先内缩再加圆角裁切，反馈落在图标与文字所在的圆角块内。
                    modifier =
                        Modifier
                            .padding(horizontal = RailItemInset)
                            .clip(RoundedCornerShape(RailItemCornerRadius)),
                )
            }
        }
    }
}
