package notifyrelay.shared.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import notifyrelay.shared.ui.navigation.Navigator
import notifyrelay.shared.ui.navigation.Route
import notifyrelay.shared.ui.screen.DeviceForwardScreen
import notifyrelay.shared.ui.screen.DeviceListContentArgs
import notifyrelay.shared.ui.screen.DeviceListScreen
import notifyrelay.shared.ui.screen.DeviceListScreenState
import notifyrelay.shared.ui.screen.HistoryScreen
import notifyrelay.shared.ui.screen.LocalMainScreenPort
import notifyrelay.shared.ui.screen.SettingsScreen
import notifyrelay.shared.ui.viewmodel.remoteFilterViewModel
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.PlainTooltip
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Snackbar
import top.yukonga.miuix.kmp.basic.SnackbarDefaults
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.SnackbarResult
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TooltipAnchorPosition
import top.yukonga.miuix.kmp.basic.TooltipBox
import top.yukonga.miuix.kmp.basic.TooltipDefaults
import top.yukonga.miuix.kmp.basic.rememberTooltipState
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Community
import top.yukonga.miuix.kmp.icon.extended.Settings
import top.yukonga.miuix.kmp.icon.extended.Tune
import top.yukonga.miuix.kmp.nav.gesture.PredictiveBackHandler
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun MainScreen(
    navigator: Navigator,
    deviceListContent: @Composable (DeviceListContentArgs) -> Unit,
    historyContent: @Composable () -> Unit,
    forwardContent: @Composable () -> Unit,
    settingsContent: @Composable () -> Unit,
) {
    val filterViewModel = remoteFilterViewModel()
    val colorScheme = MiuixTheme.colorScheme

    val mainPort = LocalMainScreenPort.current ?: error("LocalMainScreenPort 未提供")
    val isLandscape = mainPort.isLandscape()

    val showBanner = mainPort.showAutoStartBanner().value

    val bannerMsg = mainPort.bannerMessage().value

    val deviceListState = remember { DeviceListScreenState() }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    // 选中页由 pagerState.currentPage 派生，不另存一份状态：pagerState 自身经
    // rememberSaveable 与 DefaultPagerState.Saver 恢复 currentPage，底栏高亮因此不会与当前页脱节。
    val selectedTab = pagerState.currentPage
    val coroutineScope = rememberCoroutineScope()

    // 切子页请求统一从「历史」大页落地：请求方只写宿主注入的 HistoryTabRequest，底部页签在此对齐
    val historyTabRequest = notifyrelay.shared.ui.navigation.LocalHistoryTabRequest.current
    val requestedHistoryTab = historyTabRequest?.requestedTab?.value
    LaunchedEffect(requestedHistoryTab) {
        if (requestedHistoryTab != null && pagerState.currentPage != 0) {
            pagerState.animateScrollToPage(0)
        }
    }

    MainScreenBackHandler(selectedTab, pagerState, navigator, deviceListState)
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(showBanner, bannerMsg, snackbarHostState) {
        withContext(NonCancellable) {
            snackbarHostState.newestSnackbarData()?.dismiss()
        }
        val message = bannerMsg
        if (!showBanner || message.isNullOrBlank()) return@LaunchedEffect

        val result =
            snackbarHostState.showSnackbar(
                message = message,
                actionLabel = "前往设置",
                withDismissAction = true,
                duration = SnackbarDuration.Indefinite,
            )
        if (result == SnackbarResult.ActionPerformed) {
            mainPort.openAppSettings()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = {
                SnackbarHost(
                    state = snackbarHostState,
                    content = { data ->
                        Snackbar(
                            data = data,
                            colors =
                                SnackbarDefaults.snackbarColors(
                                    containerColor = MiuixTheme.colorScheme.error,
                                    contentColor = MiuixTheme.colorScheme.onError,
                                    actionContainerColor = MiuixTheme.colorScheme.onError,
                                    actionContentColor = MiuixTheme.colorScheme.error,
                                    dismissActionContentColor = MiuixTheme.colorScheme.onError,
                                ),
                        )
                    },
                )
            },
            bottomBar = {
                MainBottomBar(
                    selectedTab = selectedTab,
                    onSelect = { index ->
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(index)
                        }
                    },
                )
            },
            containerColor = colorScheme.background,
        ) { paddingValues ->
            if (isLandscape) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(colorScheme.background)
                            .padding(paddingValues),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .width(220.dp)
                                .fillMaxHeight()
                                .background(colorScheme.background),
                    ) {
                        DeviceListScreen(navigator, deviceListState, content = deviceListContent)
                    }
                    HorizontalPager(
                        state = pagerState,
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        userScrollEnabled = false,
                    ) { page ->
                        when (page) {
                            0 -> historyContent()
                            1 -> forwardContent()
                            2 -> settingsContent()
                        }
                    }
                }
            } else {
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(colorScheme.background)
                            .padding(paddingValues),
                ) {
                    DeviceListScreen(navigator, deviceListState, content = deviceListContent)
                    HorizontalPager(
                        state = pagerState,
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        userScrollEnabled = false,
                    ) { page ->
                        when (page) {
                            0 -> historyContent()
                            1 -> forwardContent()
                            2 -> settingsContent()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MainScreenBackHandler(
    selectedTab: Int,
    pagerState: PagerState,
    navigator: Navigator,
    deviceListState: DeviceListScreenState,
) {
    val mainPort = LocalMainScreenPort.current ?: error("LocalMainScreenPort 未提供")
    var backPressedTime by remember { mutableLongStateOf(0L) }
    val exitInterval = 2000L
    val coroutineScope = rememberCoroutineScope()

    val isBackHandlerEnabled by remember {
        derivedStateOf {
            navigator.current() is Route.Main &&
                navigator.backStackSize() == 1
        }
    }

    PredictiveBackHandler(
        enabled = isBackHandlerEnabled,
        onProgress = {},
        onCommit = {
            if (deviceListState.hasAnyDialogShowing()) {
                deviceListState.dismissAllDialogs()
            } else if (selectedTab != 0) {
                coroutineScope.launch {
                    pagerState.animateScrollToPage(0)
                }
            } else {
                val currentTime = System.currentTimeMillis()
                if (currentTime - backPressedTime < exitInterval) {
                    mainPort.finish()
                } else {
                    mainPort.showExitHint()
                    backPressedTime = currentTime
                }
            }
        },
        onCancel = {},
    )
}

/** 底栏三个目的地，顺序与 Pager 页序一致。 */
private val MAIN_BOTTOM_ITEMS =
    listOf(
        Triple("历史", MiuixIcons.Community, 0),
        Triple("设备互联与增强", MiuixIcons.Settings, 1),
        Triple("设置", MiuixIcons.Tune, 2),
    )

/**
 * 主界面悬浮底栏。
 *
 * 窗口 insets 由 [FloatingNavigationBar] 自身处理，调用方不得再叠加 navigationBarsPadding，
 * 否则底部会多出一倍留白。
 *
 * @param selectedTab 当前选中页索引，与 Pager 的 currentPage 同源。
 * @param onSelect 选中某页时回调，参数为目标页索引。
 */
@Composable
private fun MainBottomBar(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
) {
    // 底栏在屏幕底部，提示统一朝上展开；位置不足时组件自行翻转到另一侧
    val tooltipPosition = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above)
    FloatingNavigationBar {
        MAIN_BOTTOM_ITEMS.forEach { (label, icon, index) ->
            TooltipBox(
                positionProvider = tooltipPosition,
                tooltip = {
                    PlainTooltip {
                        Text(text = label)
                    }
                },
                state = rememberTooltipState(),
            ) {
                FloatingNavigationBarItem(
                    selected = selectedTab == index,
                    onClick = { onSelect(index) },
                    icon = icon,
                    label = label,
                )
            }
        }
    }
}
