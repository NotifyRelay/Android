package com.xzyht.notifyrelay.ui.activity

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.xzyht.notifyrelay.base.util.IntentUtils
import com.xzyht.notifyrelay.feature.sync.MessageBuilder
import com.xzyht.notifyrelay.port.ProvideGuideResources
import com.xzyht.notifyrelay.shared.feature.appslist.viewmodel.remoteFilterViewModel
import com.xzyht.notifyrelay.shared.feature.device.viewmodel.LocalDevicePortsProvider
import com.xzyht.notifyrelay.shared.ui.common.layout.ScrollableTopAppBarPage
import com.xzyht.notifyrelay.shared.ui.common.theme.NotifyRelayAppRoot
import com.xzyht.notifyrelay.shared.ui.common.theme.isDarkTheme
import com.xzyht.notifyrelay.shared.ui.common.theme.rememberThemeBaseIndex
import com.xzyht.notifyrelay.shared.ui.dialog.ShareTargetDialogHost
import com.xzyht.notifyrelay.shared.ui.navigation.AppNavDisplay
import com.xzyht.notifyrelay.shared.ui.navigation.LocalNavigator
import com.xzyht.notifyrelay.shared.ui.navigation.Navigator
import com.xzyht.notifyrelay.shared.ui.navigation.Route
import com.xzyht.notifyrelay.shared.ui.navigation.commonSettingsRoutes
import com.xzyht.notifyrelay.shared.ui.navigation.superIslandRoutes
import com.xzyht.notifyrelay.shared.ui.pages.about.DeveloperModeScreen
import com.xzyht.notifyrelay.shared.ui.pages.chat.UIChatTest
import com.xzyht.notifyrelay.shared.ui.pages.clipboard.ClipboardSyncPage
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.DeviceForwardScreen
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.DeviceListTabContent
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.HistoryTabContent
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.MainScreen
import com.xzyht.notifyrelay.shared.ui.pages.media.MusicControlPage
import com.xzyht.notifyrelay.shared.ui.pages.settings.SettingsAboutScreen
import com.xzyht.notifyrelay.shared.ui.pages.settings.SettingsDeveloperModeScreen
import com.xzyht.notifyrelay.shared.ui.pages.settings.SettingsScreen
import com.xzyht.notifyrelay.ui.devtools.NotificationFieldDumpPage
import com.xzyht.notifyrelay.ui.pages.about.SetupSystemBars
import com.xzyht.notifyrelay.ui.pages.about.UIAbout
import com.xzyht.notifyrelay.ui.pages.scrcpy.ScrcpyAdvancedScreen
import com.xzyht.notifyrelay.ui.pages.scrcpy.ScrcpyDeviceScreen
import com.xzyht.notifyrelay.ui.pages.scrcpy.SettingsScrcpyScreen
import com.xzyht.notifyrelay.ui.pages.scrcpy.SettingsScrcpyVirtualButtonsScreen

/**
 * `MainActivity` 的 Compose 内容根：主题（含跟随系统/手动切换）与 Miuix 导航图。
 *
 * 仅做声明式搬移，行为与原 `setContent { ... }` 内联实现一致。
 */
@Composable
internal fun MainActivityContent(navigator: Navigator) {
    val context = LocalContext.current
    val systemDarkTheme = isSystemInDarkTheme()
    val themeBaseIndex = rememberThemeBaseIndex()
    val isDarkTheme = isDarkTheme(themeBaseIndex, systemDarkTheme)

    NotifyRelayAppRoot(
        darkTheme = isDarkTheme,
        systemBars = { SetupSystemBars(it) },
        contentInsets = WindowInsets(0, 0, 0, 0),
    ) {
        val filterViewModel = remoteFilterViewModel()
        val devicePortsProvider = LocalDevicePortsProvider.current ?: error("LocalDevicePortsProvider 未提供")
        // chatPort 在组合期取一次，发送回调内复用
        val chatPort = devicePortsProvider.chat()

        CompositionLocalProvider(
            LocalNavigator provides navigator,
        ) {
            // 关于页的开源许可子页与权限说明子页读取构建期生成的 raw 资源
            ProvideGuideResources {
                // overlay 系弹窗依赖 Scaffold 提供的 popup host：分享目标选择弹窗
                // 需在 Scaffold 内承载，否则弹窗内容不渲染。
                ShareTargetDialogHost(
                    queryPort = devicePortsProvider.query(),
                )
                AppNavDisplay(navigator = navigator) {
                    entry<Route.Main> {
                        MainScreen(
                            navigator = navigator,
                            deviceListContent = { args -> DeviceListTabContent(args) },
                            historyContent = {
                                HistoryTabContent(navigator) {
                                    UIChatTest(
                                        deviceManager = chatPort,
                                        onSendMessage = { input ->
                                            MessageBuilder.sendChatMessage(
                                                context,
                                                input,
                                                chatPort,
                                            )
                                        },
                                    )
                                }
                            },
                            forwardContent = { DeviceForwardScreen(filterViewModel = filterViewModel, clipboardSync = { ClipboardSyncPage() }, musicControl = { MusicControlPage() }, scrcpyScreen = { deviceInfo, _ -> ScrcpyDeviceScreen(deviceInfo) }) },
                            settingsContent = { SettingsScreen() },
                        )
                    }
                    entry<Route.ScrcpyAdvanced> { ScrcpyAdvancedScreen() }
                    commonSettingsRoutes()
                    superIslandRoutes(navigator)
                    entry<Route.SettingsDeveloperMode> {
                        // 通知字段转储为 Android 专有页面：经本地状态在开发者选项内切换显示
                        var showDumpPage by rememberSaveable { mutableStateOf(false) }
                        if (showDumpPage) {
                            ScrollableTopAppBarPage(
                                title = "通知字段转储",
                                onBack = { showDumpPage = false },
                            ) {
                                NotificationFieldDumpPage()
                            }
                        } else {
                            SettingsDeveloperModeScreen {
                                DeveloperModeScreen(
                                    onOpenGuideBranch = { branch ->
                                        val intent =
                                            IntentUtils
                                                .createIntent(context, GuideActivity::class.java)
                                        intent.putExtra("fromInternal", true)
                                        intent.putExtra("forceBranch", branch)
                                        IntentUtils
                                            .startActivity(context, intent, true)
                                    },
                                    onOpenDumpPage = { showDumpPage = true },
                                )
                            }
                        }
                    }
                    entry<Route.SettingsScrcpy> {
                        SettingsScrcpyScreen()
                    }
                    entry<Route.SettingsScrcpyVirtualButtons> {
                        SettingsScrcpyVirtualButtonsScreen()
                    }
                    entry<Route.SettingsAbout> {
                        SettingsAboutScreen {
                            UIAbout(
                                onOpenLicenses = { navigator.push(Route.SettingsLicenses) },
                            )
                        }
                    }
                }
            }
        }
    }
}
