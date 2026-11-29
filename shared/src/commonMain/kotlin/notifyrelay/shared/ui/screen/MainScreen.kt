package notifyrelay.shared.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import notifyrelay.shared.ui.common.LocalGlassBackdrop
import notifyrelay.shared.ui.navigation.Navigator
import notifyrelay.shared.ui.navigation.Route
import notifyrelay.shared.ui.port.LocalGlassRenderPort
import notifyrelay.shared.ui.screen.DeviceForwardScreen
import notifyrelay.shared.ui.screen.DeviceListContentArgs
import notifyrelay.shared.ui.screen.DeviceListScreen
import notifyrelay.shared.ui.screen.DeviceListScreenState
import notifyrelay.shared.ui.screen.HistoryScreen
import notifyrelay.shared.ui.screen.LocalMainScreenPort
import notifyrelay.shared.ui.screen.SettingsScreen
import notifyrelay.shared.ui.viewmodel.remoteFilterViewModel
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Snackbar
import top.yukonga.miuix.kmp.basic.SnackbarDefaults
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.SnackbarResult
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.glass.Community
import top.yukonga.miuix.kmp.icon.glass.SettingsOutline
import top.yukonga.miuix.kmp.icon.glass.Tune
import top.yukonga.miuix.kmp.nav.gesture.PredictiveBackHandler
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec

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

    val deviceListState = rememberDeviceListScreenState()

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    val coroutineScope = rememberCoroutineScope()
    val navState = rememberMainNavState(pagerState, coroutineScope)
    val selectedTab by navState.selectedPageState
    val pagerFling = PagerDefaults.flingBehavior(pagerState, snapAnimationSpec = PagerNavigationSpringSpec)

    // 手势切换大页时同步选中态；navState 在程序化动画期间会忽略该同步。
    LaunchedEffect(navState) {
        snapshotFlow { pagerState.currentPage }.collect { navState.syncPage() }
    }

    // 切子页请求统一从「历史」大页落地：请求方只写宿主注入的 HistoryTabRequest，底部页签在此对齐
    val historyTabRequest = notifyrelay.shared.ui.navigation.LocalHistoryTabRequest.current
    val requestedHistoryTab = historyTabRequest?.requestedTab?.value
    LaunchedEffect(requestedHistoryTab) {
        if (requestedHistoryTab != null && navState.selectedPage != 0) {
            navState.animateToPage(0)
        }
    }

    MainScreenBackHandler(navState, navigator, deviceListState)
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

    // 底栏始终为玻璃形态，因此始终建立不含自身的采样源：内容进录制层，底栏作为兄弟节点
    // 悬浮在它之上。弹窗等其余玻璃组件仍受开关控制，未开启时不下发采样源。
    val barBackdrop = rememberLayerBackdrop()
    // 订阅玻璃开关：切换后弹窗与抽屉的采样源随之启停
    val glassPort = LocalGlassRenderPort.current
    var glassEnabled by remember { mutableStateOf(glassPort.enabled()) }
    DisposableEffect(glassPort) {
        val listener = { glassEnabled = glassPort.enabled() }
        glassPort.addListener(listener)
        onDispose { glassPort.removeListener(listener) }
    }
    val overlayBackdrop = if (glassEnabled) barBackdrop else null
    val layoutDirection = LocalLayoutDirection.current

    Box(modifier = Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalGlassBackdrop provides overlayBackdrop) {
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
                        onSelect = { index -> navState.animateToPage(index) },
                        backdrop = barBackdrop,
                    )
                },
                containerColor = colorScheme.background,
            ) { paddingValues ->
                // 底栏悬浮覆盖、不占内容高度：内容完整延伸到其下方，
                // 固定在底部的操作按钮各自抬高（见 HistoryClearScaffold）。
                val contentPadding =
                    PaddingValues(
                        start = paddingValues.calculateStartPadding(layoutDirection),
                        top = paddingValues.calculateTopPadding(),
                        end = paddingValues.calculateEndPadding(layoutDirection),
                    )
                Box(
                    modifier = Modifier.fillMaxSize().layerBackdrop(barBackdrop),
                ) {
                    if (isLandscape) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .background(colorScheme.background)
                                    .padding(contentPadding),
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
                                flingBehavior = pagerFling,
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
                                    .padding(contentPadding),
                        ) {
                            DeviceListScreen(navigator, deviceListState, content = deviceListContent)
                            HorizontalPager(
                                state = pagerState,
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                userScrollEnabled = false,
                                flingBehavior = pagerFling,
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
    }
}

/**
 * 主界面的页内返回：只处理「栈停在根路由」这一种情形。
 *
 * 栈深大于 1 时返回由 [NavDisplay] 内置手势接管，本处理器不武装，避免两套手势争用同一段
 * 预测返回流。[onProgress] 留空表示页内返回没有可跟手的位移：关弹窗、回首个页签与双击退出
 * 都在提交时一次性完成。
 */
@Composable
private fun MainScreenBackHandler(
    navState: MainNavState,
    navigator: Navigator,
    deviceListState: DeviceListScreenState,
) {
    val mainPort = LocalMainScreenPort.current ?: error("LocalMainScreenPort 未提供")
    var backPressedTime by remember { mutableLongStateOf(0L) }
    val exitInterval = 2000L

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
            } else if (navState.selectedPage != 0) {
                navState.animateToPage(0)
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

/**
 * 底栏为内容让出的高度。
 *
 * 底栏悬浮在内容之上、不占布局高度，因此列表末尾要与它等高留白，否则最后一条被遮住；
 * 页面内悬浮操作按钮的抬升取同一值，两者相对底栏的位置才一致。
 */
val BottomBarClearance = 72.dp

/** 底栏三个目的地，顺序与 Pager 页序一致。 */
private val MAIN_BOTTOM_ITEMS =
    listOf(
        Triple("历史", MiuixIcons.Glass.Community, 0),
        Triple("设备互联与增强", MiuixIcons.Glass.SettingsOutline, 1),
        Triple("设置", MiuixIcons.Glass.Tune, 2),
    )

/**
 * 主界面悬浮底栏（玻璃形态，始终启用）。
 *
 * 底栏悬浮在内容之上并自带窗口 insets 处理，因此不占用内容的布局高度。
 * [backdrop] 由调用方传入该页内容的采样源，缺失时组件回落到不透明填充。
 *
 * @param selectedTab 当前选中页索引，点击后立即更新以让底栏动画与切页同步开始。
 * @param onSelect 选中某页时回调，参数为目标页索引。
 * @param backdrop 底栏的玻璃采样源。
 * @param modifier 应用于底栏的修饰符。
 */
@Composable
private fun MainBottomBar(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    GlassNavigationBar(
        items = MAIN_BOTTOM_ITEMS.map { (label, icon, _) -> GlassNavigationItem(icon = icon, label = label) },
        selectedIndex = selectedTab,
        onSelect = onSelect,
        backdrop = backdrop,
        modifier = modifier,
    )
}
