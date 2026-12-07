package com.xzyht.notifyrelay.shared.ui.pages.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.shared.ui.common.layout.ScrollableTopAppBarPage
import com.xzyht.notifyrelay.shared.ui.navigation.LocalNavigator
import com.xzyht.notifyrelay.shared.ui.navigation.Route
import com.xzyht.notifyrelay.shared.ui.pages.clipboard.UILocalFilter
import com.xzyht.notifyrelay.shared.ui.pages.clipboard.UIRemoteFilter
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.nav.transition.navTransitionSource
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 设置页面屏幕
 * 传统 Preference 多子页类型：主页为设置项列表，点击进入对应子页
 *
 * @param showOverlayEntry 是否显示「叠加层」入口；仅桌面端为 true
 */
@Composable
fun SettingsScreen(showOverlayEntry: Boolean = false) {
    val navigator = LocalNavigator.current
    val settingsPort = LocalSettingsPort.current
    val colorScheme = MiuixTheme.colorScheme
    var isDeveloperModeEnabled by remember {
        mutableStateOf(settingsPort?.isDeveloperModeEnabled() ?: false)
    }

    // 开发者模式开关在「关于」子页内改动，回到本页需要重新读取。
    // 未开玻璃时本页在栈顶重组不重进，故以返回栈深度的变化作为「回到本页」的信号：
    // 只有从子页回退时深度下降，向前进入子页时深度上升但不影响结果。
    LaunchedEffect(navigator.backStackSize()) {
        isDeveloperModeEnabled = settingsPort?.isDeveloperModeEnabled() ?: false
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(top = 12.dp),
    ) {
        ArrowPreference(
            title = "远程过滤",
            summary = "远程通知过滤与黑白名单",
            onClick = { navigator.push(Route.SettingsRemoteFilter) },
            modifier =
                Modifier
                    .padding(horizontal = 16.dp)
                    .navTransitionSource(Route.SettingsRemoteFilter, containerColor = colorScheme.surfaceContainer, cornerRadius = 0.dp),
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 32.dp))
        ArrowPreference(
            title = "本地过滤",
            summary = "本机通知过滤设置",
            onClick = { navigator.push(Route.SettingsLocalFilter) },
            modifier =
                Modifier
                    .padding(horizontal = 16.dp)
                    .navTransitionSource(Route.SettingsLocalFilter, containerColor = colorScheme.surfaceContainer, cornerRadius = 0.dp),
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 32.dp))
        ArrowPreference(
            title = "超级岛",
            summary = "超级岛读取、显示与镜像过滤",
            onClick = { navigator.push(Route.SettingsSuperIsland) },
            modifier =
                Modifier
                    .padding(horizontal = 16.dp)
                    .navTransitionSource(Route.SettingsSuperIsland, containerColor = colorScheme.surfaceContainer, cornerRadius = 0.dp),
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 32.dp))
        ArrowPreference(
            title = "屏幕镜像",
            summary = "Scrcpy 屏幕镜像设置",
            onClick = { navigator.push(Route.SettingsScrcpy) },
            modifier =
                Modifier
                    .padding(horizontal = 16.dp)
                    .navTransitionSource(Route.SettingsScrcpy, containerColor = colorScheme.surfaceContainer, cornerRadius = 0.dp),
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 32.dp))
        ArrowPreference(
            title = "外观",
            summary = "外观模式设置",
            onClick = { navigator.push(Route.SettingsAppearance) },
            modifier =
                Modifier
                    .padding(horizontal = 16.dp)
                    .navTransitionSource(Route.SettingsAppearance, containerColor = colorScheme.surfaceContainer, cornerRadius = 0.dp),
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 32.dp))
        // 叠加层为桌面端专有能力：Android 端不显示该入口
        if (showOverlayEntry) {
            ArrowPreference(
                title = "叠加层",
                summary = "媒体卡、超级岛与通知卡片的显示设置",
                onClick = { navigator.push(Route.SettingsOverlay) },
                modifier =
                    Modifier
                        .padding(horizontal = 16.dp)
                        .navTransitionSource(Route.SettingsOverlay, containerColor = colorScheme.surfaceContainer, cornerRadius = 0.dp),
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 32.dp))
        }
        ArrowPreference(
            title = "关于",
            summary = "版本、更新与下载设置",
            onClick = { navigator.push(Route.SettingsAbout) },
            modifier =
                Modifier
                    .padding(horizontal = 16.dp)
                    .navTransitionSource(Route.SettingsAbout, containerColor = colorScheme.surfaceContainer, cornerRadius = 0.dp),
        )
        if (isDeveloperModeEnabled) {
            HorizontalDivider(modifier = Modifier.padding(horizontal = 32.dp))
            ArrowPreference(
                title = "开发者选项",
                summary = "开发者调试设置",
                onClick = { navigator.push(Route.SettingsDeveloperMode) },
                modifier =
                    Modifier
                        .padding(horizontal = 16.dp)
                        .navTransitionSource(Route.SettingsDeveloperMode, containerColor = colorScheme.surfaceContainer, cornerRadius = 0.dp),
            )
        }
    }
}

/**
 * 设置子页公共容器
 * 统一 TopAppBar 与返回导航，子页只需提供标题与内容
 */
@Composable
fun SettingsSubPage(
    title: String,
    content: @Composable BoxScope.() -> Unit,
) {
    val navigator = LocalNavigator.current
    ScrollableTopAppBarPage(
        title = title,
        onBack = { navigator.pop() },
    ) {
        content()
    }
}

@Composable
fun SettingsRemoteFilterScreen() = SettingsSubPage("远程过滤") { UIRemoteFilter() }

@Composable
fun SettingsLocalFilterScreen() = SettingsSubPage("本地过滤") { UILocalFilter() }

@Composable
fun SettingsSuperIslandScreen(content: @Composable () -> Unit) = SettingsSubPage("超级岛") { content() }

/** 超级岛测试子页：按模板库样本逐个触发展示。 */
@Composable
fun SettingsSuperIslandTestScreen(content: @Composable () -> Unit) = SettingsSubPage("超级岛测试") { content() }

@Composable
fun SettingsDeveloperModeScreen(content: @Composable () -> Unit) = SettingsSubPage("开发者选项") { content() }

/**
 * 屏幕镜像设置子页（含 TopAppBar）
 */

@Composable
fun SettingsAboutScreen(content: @Composable () -> Unit) = SettingsSubPage("关于") { content() }

@Composable
fun SettingsAppearanceScreen() = SettingsSubPage("外观") { UIAppearance() }

/** 叠加层设置子页（仅桌面端注册内容）。 */
@Composable
fun SettingsOverlayScreen(content: @Composable () -> Unit) = SettingsSubPage("叠加层") { content() }

/** 叠加层-通知与媒体卡子页（仅桌面端注册内容）。 */
@Composable
fun SettingsOverlayNotificationsScreen(content: @Composable () -> Unit) = SettingsSubPage("通知与媒体卡") { content() }

/** 叠加层-余额子页（仅桌面端注册内容）。 */
@Composable
fun SettingsOverlayBalanceScreen(content: @Composable () -> Unit) = SettingsSubPage("DeepSeek 余额") { content() }

/** 叠加层-设备电池子页（仅桌面端注册内容）。 */
@Composable
fun SettingsOverlayBatteryScreen(content: @Composable () -> Unit) = SettingsSubPage("设备电池") { content() }

/** 叠加层-键盘子页（仅桌面端注册内容）。 */
@Composable
fun SettingsOverlayKeyboardScreen(content: @Composable () -> Unit) = SettingsSubPage("键盘监控") { content() }

/** 叠加层-时间子页（仅桌面端注册内容）。 */
@Composable
fun SettingsOverlayClockScreen(content: @Composable () -> Unit) = SettingsSubPage("时间元素") { content() }
