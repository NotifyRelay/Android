package com.xzyht.notifyrelay.shared.ui.navigation

import com.xzyht.notifyrelay.shared.ui.pages.settings.SettingsAppearanceScreen
import com.xzyht.notifyrelay.shared.ui.pages.settings.SettingsLicensesScreen
import com.xzyht.notifyrelay.shared.ui.pages.settings.SettingsLocalFilterScreen
import com.xzyht.notifyrelay.shared.ui.pages.settings.SettingsRemoteFilterScreen
import top.yukonga.miuix.kmp.nav.core.NavEntryBuilder

/**
 * 两端共用的设置子页路由。
 *
 * 两端各自的差异页（关于、开发者选项、屏幕镜像、叠加层）仍由宿主在自己的导航图里注册。
 */
fun NavEntryBuilder.commonSettingsRoutes() {
    entry<Route.SettingsRemoteFilter> { SettingsRemoteFilterScreen() }
    entry<Route.SettingsLocalFilter> { SettingsLocalFilterScreen() }
    entry<Route.SettingsLicenses> { SettingsLicensesScreen() }
    entry<Route.SettingsAppearance> { SettingsAppearanceScreen() }
}
