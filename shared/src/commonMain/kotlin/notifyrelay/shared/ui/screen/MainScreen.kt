package notifyrelay.shared.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import notifyrelay.shared.ui.common.AppGlass
import notifyrelay.shared.ui.common.AppGlassHost
import notifyrelay.shared.ui.navigation.Navigator
import notifyrelay.shared.ui.navigation.Route
import notifyrelay.shared.ui.screen.DeviceForwardScreen
import notifyrelay.shared.ui.screen.DeviceListContentArgs
import notifyrelay.shared.ui.screen.DeviceListScreen
import notifyrelay.shared.ui.screen.DeviceListScreenState
import notifyrelay.shared.ui.screen.HistoryScreen
import notifyrelay.shared.ui.screen.LocalMainScreenPort
import notifyrelay.shared.ui.screen.SettingsScreen
import notifyrelay.shared.ui.screen.devicelist.DeviceButton
import notifyrelay.shared.ui.screen.devicelist.LocalDeviceListPort
import notifyrelay.shared.ui.viewmodel.devicePortsViewModel
import notifyrelay.shared.ui.viewmodel.remoteFilterViewModel
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Snackbar
import top.yukonga.miuix.kmp.basic.SnackbarDefaults
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.SnackbarResult
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassMotion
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

    // 竖屏设备栏与横屏侧栏同一种纵向排列：把列表的横屏标记固定为 true
    val portraitDeviceListContent: @Composable (DeviceListContentArgs) -> Unit = { args ->
        deviceListContent(args.copy(isLandscape = true))
    }

    // 竖屏设备栏默认收起，点击内容区收起
    var devicePanelExpanded by remember { mutableStateOf(false) }
    val contentInteraction = remember { MutableInteractionSource() }
    val selectedDevice by GlobalSelectedDeviceHolder.current()
    // 本机电量在组合期内读取，平台侧电量变化可驱动入口按钮重组
    val deviceListPort = LocalDeviceListPort.current
    val localBatteryLevel = deviceListPort?.localBatteryLevel() ?: 100
    val localChargingState = deviceListPort?.localChargingState() ?: '0'
    // 设备在线状态与设备列表同一来源；收起态入口只在设备在线时显示电量图标
    val deviceMap by devicePortsViewModel().queryPort().devices.collectAsState(initial = emptyMap())
    val deviceStates = remember(deviceMap) { deviceMap.mapValues { it.value.second } }

    val showBanner = mainPort.showAutoStartBanner().value

    val bannerMsg = mainPort.bannerMessage().value

    val deviceListState = rememberDeviceListScreenState()

    val navState = rememberMainNavState()
    val selectedTab by navState.selectedPageState

    // 切子页请求统一从「历史」大页落地：请求方只写宿主注入的 HistoryTabRequest，底部页签在此对齐
    val historyTabRequest = notifyrelay.shared.ui.navigation.LocalHistoryTabRequest.current
    val requestedHistoryTab = historyTabRequest?.requestedTab?.value
    LaunchedEffect(requestedHistoryTab) {
        if (requestedHistoryTab != null && navState.selectedPage != 0) {
            navState.select(0)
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

    val layoutDirection = LocalLayoutDirection.current

    // 内容区在 Scaffold 内边距之下的高度，展开态设备栏与之等高
    var contentAreaHeight by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current

    AppGlassHost {
        val barBackdrop = AppGlass.Backdrop.current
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
                    // 横屏由左侧 rail 承担一级导航。底栏按 miuix 的导航显隐弹簧整块缩放淡出，
                    // 过渡结束后连同玻璃材质一起离开组合，不在场时不再采样与绘制。
                    AnimatedVisibility(
                        visible = !isLandscape,
                        enter =
                            fadeIn(animationSpec = GlassMotion.navContentFloat()) +
                                scaleIn(
                                    animationSpec = GlassMotion.navShowHide(),
                                    initialScale = GlassMotion.NAV_HIDE_SCALE,
                                ),
                        exit =
                            fadeOut(animationSpec = GlassMotion.navContentFloat()) +
                                scaleOut(
                                    animationSpec = GlassMotion.navShowHide(),
                                    targetScale = GlassMotion.NAV_HIDE_SCALE,
                                ),
                    ) {
                        MainBottomBar(
                            selectedTab = selectedTab,
                            onSelect = { index -> navState.select(index) },
                            backdrop = barBackdrop,
                        )
                    }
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
                // 竖屏设备栏宽度：展开走向外生长的弹簧，收起用更短的弹簧。
                // 宽度到零后面板离开组合，不留下占位的空栏。
                val panelWidth by animateDpAsState(
                    targetValue = if (devicePanelExpanded && !isLandscape) DevicePanelBodyWidth else 0.dp,
                    animationSpec = if (devicePanelExpanded) GlassMotion.barExpand<Dp>() else GlassMotion.barCollapse<Dp>(),
                    label = "DevicePanelWidth",
                )

                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .then(if (barBackdrop != null) Modifier.layerBackdrop(barBackdrop) else Modifier),
                ) {
                    CompositionLocalProvider(AppGlass.Backdrop provides null) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .background(colorScheme.background)
                                    .padding(contentPadding)
                                    .onSizeChanged { contentAreaHeight = with(density) { it.height.toDp() } },
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    // 左侧 rail：竖屏离场，横屏落位。固定窄条形态，宽度取 RailWidth。
                                    // 选中项由组件自身的圆角底衬标出，按压反馈与无障碍语义一并由组件提供。
                                    AnimatedVisibility(
                                        visible = isLandscape,
                                        enter = fadeIn(animationSpec = GlassMotion.navContentFloat()),
                                        exit = fadeOut(animationSpec = GlassMotion.navContentFloat()),
                                    ) {
                                        MainRail(
                                            selectedTab = selectedTab,
                                            onSelect = { index -> navState.select(index) },
                                        )
                                    }

                                    // 二级设备栏：横屏为常驻侧栏，竖屏为可收起面板，二者都占 Row 的一列
                                    if (isLandscape) {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .width(DevicePanelBodyWidth)
                                                    .fillMaxHeight()
                                                    .background(colorScheme.background),
                                        ) {
                                            DeviceListScreen(navigator, deviceListState, content = deviceListContent)
                                        }
                                    }

                                    Box(
                                        modifier =
                                            Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .then(
                                                    if (isLandscape) {
                                                        Modifier
                                                    } else {
                                                        Modifier.clickable(
                                                            interactionSource = contentInteraction,
                                                            indication = null,
                                                        ) { devicePanelExpanded = false }
                                                    },
                                                ),
                                    ) {
                                        // 入口在两种状态下都占住页签行左侧的位置，展开后仍可见
                                        val tabRowLeading: (@Composable () -> Unit)? =
                                            if (!isLandscape) {
                                                {
                                                    // 收起态入口复用设备列表的同一套按钮，点击展开设备栏
                                                    val current = selectedDevice
                                                    Box(modifier = Modifier.widthIn(max = DevicePanelEntryMaxWidth)) {
                                                        DeviceButton(
                                                            device = current,
                                                            selected = true,
                                                            onClick = { devicePanelExpanded = true },
                                                            batteryLevel = current?.batteryLevel ?: localBatteryLevel,
                                                            chargingState = current?.chargingStatus ?: localChargingState,
                                                            // 本机入口恒在线；选中设备沿用设备列表的在线状态
                                                            isOnline = current?.let { deviceStates[it.uuid] == true } ?: true,
                                                            isLandscape = false,
                                                            colorScheme = colorScheme,
                                                            textStyles = MiuixTheme.textStyles,
                                                        )
                                                    }
                                                }
                                            } else {
                                                null
                                            }
                                        CompositionLocalProvider(LocalTabRowLeading provides tabRowLeading) {
                                            when (selectedTab) {
                                                0 -> historyContent()
                                                1 -> forwardContent()
                                                else -> settingsContent()
                                            }
                                        }
                                    }
                                }

                                // 竖屏展开面板覆盖在内容区左侧，宽度生长；收起后整块离开组合
                                if (panelWidth > 0.dp) {
                                    DevicePanel(
                                        width = panelWidth,
                                        height = contentAreaHeight,
                                    ) {
                                        DeviceListScreen(navigator, deviceListState, content = portraitDeviceListContent)
                                    }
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
                navState.select(0)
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
