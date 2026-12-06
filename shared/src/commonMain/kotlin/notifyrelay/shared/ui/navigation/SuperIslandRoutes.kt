package notifyrelay.shared.ui.navigation

import notifyrelay.shared.ui.pages.settings.SettingsSuperIslandScreen
import notifyrelay.shared.ui.pages.settings.SettingsSuperIslandTestScreen
import notifyrelay.shared.ui.pages.superisland.SuperIslandTestPage
import notifyrelay.shared.ui.pages.superisland.UISuperIslandSettings
import top.yukonga.miuix.kmp.nav.core.NavEntryBuilder

/**
 * 注册超级岛设置页与它的测试页。
 *
 * 两端的设置页内容与跳转完全一致，差异只在各自路由表中的其他条目，
 * 因此这段注册收敛在此，由调用方在自己的 [NavEntryBuilder] 里展开。
 *
 * @param navigator 当前导航器，用于从设置页跳转到测试页。
 */
fun NavEntryBuilder.superIslandRoutes(navigator: Navigator) {
    entry<Route.SettingsSuperIsland> {
        SettingsSuperIslandScreen {
            UISuperIslandSettings(onOpenTestBranch = { navigator.push(Route.SettingsSuperIslandTest) })
        }
    }
    entry<Route.SettingsSuperIslandTest> {
        SettingsSuperIslandTestScreen { SuperIslandTestPage() }
    }
}
