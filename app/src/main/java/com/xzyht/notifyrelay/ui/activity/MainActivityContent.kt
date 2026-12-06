package com.xzyht.notifyrelay.ui.activity

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.xzyht.notifyrelay.sync.MessageSender
import com.xzyht.notifyrelay.ui.common.SetupSystemBars
import com.xzyht.notifyrelay.ui.devtools.NotificationFieldDumpPage
import com.xzyht.notifyrelay.ui.pages.UIAbout
import com.xzyht.notifyrelay.ui.screen.ScrcpyAdvancedScreen
import com.xzyht.notifyrelay.ui.screen.ScrcpyDeviceScreen
import com.xzyht.notifyrelay.ui.screen.SettingsScrcpyScreen
import com.xzyht.notifyrelay.ui.screen.SettingsScrcpyVirtualButtonsScreen
import notifyrelay.base.util.IntentUtils
import notifyrelay.base.util.ThemeSettingsManager
import notifyrelay.shared.feature.appslist.viewmodel.remoteFilterViewModel
import notifyrelay.shared.feature.device.viewmodel.devicePortsViewModel
import notifyrelay.shared.ui.common.layout.ScrollableTopAppBarPage
import notifyrelay.shared.ui.common.theme.NotifyRelayTheme
import notifyrelay.shared.ui.dialog.ShareTargetDialogHost
import notifyrelay.shared.ui.navigation.AppNavDisplay
import notifyrelay.shared.ui.navigation.LocalNavigator
import notifyrelay.shared.ui.navigation.Navigator
import notifyrelay.shared.ui.navigation.Route
import notifyrelay.shared.ui.navigation.superIslandRoutes
import notifyrelay.shared.ui.pages.about.DeveloperModeScreen
import notifyrelay.shared.ui.pages.chat.UIChatTest
import notifyrelay.shared.ui.pages.clipboard.ClipboardSyncPage
import notifyrelay.shared.ui.pages.devicelist.DeviceForwardScreen
import notifyrelay.shared.ui.pages.devicelist.DeviceListTabContent
import notifyrelay.shared.ui.pages.devicelist.HistoryTabContent
import notifyrelay.shared.ui.pages.devicelist.MainScreen
import notifyrelay.shared.ui.pages.media.MusicControlPage
import notifyrelay.shared.ui.pages.settings.SettingsAboutScreen
import notifyrelay.shared.ui.pages.settings.SettingsAppearanceScreen
import notifyrelay.shared.ui.pages.settings.SettingsDeveloperModeScreen
import notifyrelay.shared.ui.pages.settings.SettingsLocalFilterScreen
import notifyrelay.shared.ui.pages.settings.SettingsRemoteFilterScreen
import notifyrelay.shared.ui.pages.settings.SettingsScreen
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * `MainActivity` 的 Compose 内容根：主题（含跟随系统/手动切换）与 Miuix 导航图。
 *
 * 仅做声明式搬移，行为与原 `setContent { ... }` 内联实现一致。
 */
@Composable
internal fun MainActivityContent(navigator: Navigator) {
    val context = LocalContext.current
    val systemDarkTheme = isSystemInDarkTheme()
    val themeBaseIndex = remember { mutableIntStateOf(ThemeSettingsManager.getThemeBaseIndex(context)) }

    val isDarkTheme =
        when (themeBaseIndex.intValue) {
            ThemeSettingsManager.THEME_LIGHT -> false
            ThemeSettingsManager.THEME_DARK -> true
            else -> systemDarkTheme
        }

    DisposableEffect(context) {
        val listener =
            ThemeSettingsManager.ThemeChangeListener { newBaseIndex ->
                themeBaseIndex.intValue = newBaseIndex
            }
        ThemeSettingsManager.addThemeChangeListener(context, listener)
        onDispose {
            ThemeSettingsManager.removeThemeChangeListener(context, listener)
        }
    }

    NotifyRelayTheme(darkTheme = isDarkTheme) {
        SetupSystemBars(isDarkTheme)

        val filterViewModel = remoteFilterViewModel()
        // chatPort 在组合期取一次，发送回调内复用（ViewModel 取用本身是 @Composable）
        val chatPort = devicePortsViewModel().chatPort()

        CompositionLocalProvider(
            LocalNavigator provides navigator,
        ) {
            // overlay 系弹窗依赖 Scaffold 提供的 popup host：分享目标选择弹窗
            // 需在 Scaffold 内承载，否则弹窗内容不渲染。
            Scaffold(
                containerColor = MiuixTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
            ) {
                ShareTargetDialogHost(
                    queryPort = devicePortsViewModel().queryPort(),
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
                                            MessageSender.sendChatMessage(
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
                    entry<Route.SettingsRemoteFilter> {
                        SettingsRemoteFilterScreen()
                    }
                    entry<Route.SettingsLocalFilter> {
                        SettingsLocalFilterScreen()
                    }
                    superIslandRoutes(navigator)
                    entry<Route.SettingsDeveloperMode> {
                        // 通知字段转储为 Android 专有页面：经本地状态在开发者选项内切换显示
                        var showDumpPage by remember { mutableStateOf(false) }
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
                        SettingsAboutScreen { UIAbout() }
                    }
                    entry<Route.SettingsAppearance> {
                        SettingsAppearanceScreen()
                    }
                }
            }
        }
    }
}
