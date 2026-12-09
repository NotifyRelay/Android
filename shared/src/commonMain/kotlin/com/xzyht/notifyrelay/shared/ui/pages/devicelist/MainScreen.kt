package com.xzyht.notifyrelay.shared.ui.pages.devicelist

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.device.service.callback.HandshakeRequestHandler
import com.xzyht.notifyrelay.shared.feature.device.viewmodel.devicePortsViewModel
import com.xzyht.notifyrelay.shared.ui.common.glass.AppGlass
import com.xzyht.notifyrelay.shared.ui.common.glass.AppGlassHost
import com.xzyht.notifyrelay.shared.ui.dialog.PairingMode
import com.xzyht.notifyrelay.shared.ui.navigation.LocalHistoryTabRequest
import com.xzyht.notifyrelay.shared.ui.navigation.Navigator
import com.xzyht.notifyrelay.shared.ui.navigation.Route
import com.xzyht.notifyrelay.shared.ui.pages.settings.LocalTabRowLeading
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    val colorScheme = MiuixTheme.colorScheme
    val mainPort = LocalMainScreenPort.current ?: error("LocalMainScreenPort 未提供")
    // 横屏口径与设备列表端口同源，避免两处各判一次
    val isLandscape = LocalDeviceListPort.current?.isLandscape() ?: false
    // 竖屏设备栏与横屏侧栏同一种纵向排列：把列表的横屏标记固定为 true
    val portraitDeviceListContent: @Composable (DeviceListContentArgs) -> Unit = { args ->
        deviceListContent(args.copy(isLandscape = true))
    }
    // 竖屏设备栏默认收起：展开为浮在内容之上的侧面弹出面板，由面板自身处理收起
    val devicePanelExpanded = remember { mutableStateOf(false) }
    val contentInteraction = remember { MutableInteractionSource() }
    val selectedDevice by GlobalSelectedDeviceHolder.current()
    // 本机电量在组合期内读取，平台侧电量变化可驱动入口按钮重组
    val deviceListPort = LocalDeviceListPort.current
    val localBatteryLevel = deviceListPort?.localBatteryLevel() ?: 100
    // 竖屏收起态入口的设备名宽度上限：按钮宽度有限，超出部分在可用宽度内滚动。
    val entryNameMaxWidth = DevicePanelEntryNameWidth
    val localChargingState = deviceListPort?.localChargingState() ?: '0'
    // 设备在线状态与设备列表同一来源；收起态入口只在设备在线时显示电量图标
    val deviceMap by devicePortsViewModel().queryPort().devices.collectAsState(initial = emptyMap())
    val deviceStates = remember(deviceMap) { deviceMap.mapValues { it.value.second } }
    val showBanner = mainPort.showAutoStartBanner().value
    val bannerMsg = mainPort.bannerMessage().value
    val deviceListState = rememberDeviceListScreenState()
    // 配对码弹窗挂在页面层，需要的设备管理端口在此取一次；与设备列表内的同一端口同源
    val devicePortsViewModel = devicePortsViewModel()
    val pairingDeviceManager = remember(devicePortsViewModel) { devicePortsViewModel.adminPort() }
    val pageCoroutineScope = rememberCoroutineScope()
    // 对端发起配对时的接收入口挂在页面层：设备列表在竖屏下位于侧面面板的 content 内，
    // 面板收起时该页面不组合，挂在那里会让配对请求在面板未展开时无人接收、弹窗不出现。
    DisposableEffect(pairingDeviceManager) {
        val handler =
            object : HandshakeRequestHandler {
                override fun onPairingInitRequest(
                    deviceInfo: DeviceInfo,
                    tmpPublicKey: String,
                ) {
                    pageCoroutineScope.launch {
                        deviceListState.pendingConnectDevice = deviceInfo
                        deviceListState.pairingCodeDialogMode = PairingMode.SERVER_MODE
                        deviceListState.showPairingCodeDialog = true
                    }
                }
            }
        pairingDeviceManager.handshakeRequestHandler = handler
        onDispose {
            if (pairingDeviceManager.handshakeRequestHandler === handler) {
                pairingDeviceManager.handshakeRequestHandler = null
            }
        }
    }
    val navState = rememberMainNavState()
    val selectedTab by navState.selectedPageState
    // 切子页请求统一从「历史」大页落地：请求方只写宿主注入的 HistoryTabRequest，底部页签在此对齐
    val historyTabRequest = LocalHistoryTabRequest.current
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
    AppGlassHost {
        val barBackdrop = AppGlass.LocalBackdrop.current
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
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .then(if (barBackdrop != null) Modifier.layerBackdrop(barBackdrop) else Modifier),
                ) {
                    CompositionLocalProvider(AppGlass.LocalBackdrop provides null) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .background(colorScheme.background)
                                    .padding(contentPadding),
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
                                            DeviceListScreen(deviceListState, content = deviceListContent)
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
                                                        ) { devicePanelExpanded.value = false }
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
                                                            onClick = { devicePanelExpanded.value = true },
                                                            batteryLevel = current?.batteryLevel ?: localBatteryLevel,
                                                            chargingState = current?.chargingStatus ?: localChargingState,
                                                            // 本机入口恒在线；选中设备沿用设备列表的在线状态
                                                            isOnline = current?.let { deviceStates[it.uuid] == true } ?: true,
                                                            isLandscape = false,
                                                            nameMaxWidth = entryNameMaxWidth,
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
                                // 竖屏展开的设备列表：浮在内容之上的侧面弹出面板，
                                // 点击面板外区域或按返回键收起。
                                SidePanel(
                                    visible = devicePanelExpanded,
                                    width = DevicePanelBodyWidth,
                                    onDismissRequest = { devicePanelExpanded.value = false },
                                ) {
                                    DeviceListScreen(
                                        deviceListState,
                                        content = portraitDeviceListContent,
                                    )
                                }
                                // 配对码弹窗挂在页面 Scaffold 层而不是设备列表内：它依赖 Scaffold 的
                                // popup host，挂在竖屏的 SidePanel 内会被那个 popup 的 220dp 边界裁掉，
                                // 表现为弹窗被设备面板遮蔽、无法完成配对。
                                // 已认证集合由设备列表按 deviceMap 变化自取，这里不需要回写。
                                DeviceListPairingCodeDialog(
                                    state = deviceListState,
                                    deviceManager = pairingDeviceManager,
                                    onAuthedUuidsChange = {},
                                )
                                // 删除确认弹窗同样留在页面层：它随竖屏设备面板收起会一起离开组合。
                                deviceListState.pendingDeleteDevice?.let { pendingDelete ->
                                    DeleteDeviceConfirmDialog(
                                        show = deviceListState.showDeleteConfirm,
                                        device = pendingDelete,
                                        deviceManager = pairingDeviceManager,
                                        coroutineScope = pageCoroutineScope,
                                        onRemoveAuthedUuid = { deviceListState.removeAuthedUuid(it) },
                                        onClose = { deviceListState.closeDeleteConfirm() },
                                    )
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
 * 栈深大于 1 时返回由 `NavDisplay` 内置手势接管，本处理器不武装，避免两套手势争用同一段
 * 预测返回流。`onProgress` 留空表示页内返回没有可跟手的位移：关弹窗、回首个页签与双击退出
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

/**
 * 大页选中态：当前只记录选中的页下标，切换即时生效。
 *
 * 页内容按 [selectedPage] 直接渲染，滚动手势不再参与页切换。
 */
@Stable
private class MainNavState {
    private val _selectedPage = mutableIntStateOf(0)

    /** 选中页下标的状态，供 Compose 订阅。 */
    val selectedPageState = _selectedPage

    /** 当前选中的页下标。 */
    val selectedPage: Int get() = _selectedPage.intValue

    /**
     * 切到指定页。
     *
     * @param target 目标页下标；越界或已是当前页时不动作
     */
    fun select(target: Int) {
        if (target == selectedPage) return
        _selectedPage.intValue = target
    }
}

/** 创建并记住 [MainNavState]。 */
@Composable
private fun rememberMainNavState(): MainNavState = remember { MainNavState() }

/** 主界面所需的平台能力。 */
interface MainScreenPort {
    /** 是否显示自启动提示横幅。 */
    fun showAutoStartBanner(): State<Boolean>

    /** 自启动提示文案。 */
    fun bannerMessage(): State<String?>

    /** 打开本应用的系统设置页。 */
    fun openAppSettings()

    /** 结束宿主界面。 */
    fun finish()

    /** 提示「再次返回以退出应用」。 */
    fun showExitHint()
}

/** 由宿主提供实现。 */
val LocalMainScreenPort = staticCompositionLocalOf<MainScreenPort?> { null }
