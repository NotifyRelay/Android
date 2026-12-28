package com.xzyht.notifyrelay.shared.ui.pages.devicelist

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.device.service.callback.HandshakeRequestHandler
import com.xzyht.notifyrelay.domain.feature.media.MiPlayAudioPortRegistry
import com.xzyht.notifyrelay.domain.feature.media.MiPlayPhase
import com.xzyht.notifyrelay.domain.feature.media.MiPlayState
import com.xzyht.notifyrelay.shared.feature.device.viewmodel.LocalDevicePortsProvider
import com.xzyht.notifyrelay.shared.ui.common.battery.BatteryIconConverter
import com.xzyht.notifyrelay.shared.ui.common.glass.AppGlass
import com.xzyht.notifyrelay.shared.ui.common.glass.AppGlassHost
import com.xzyht.notifyrelay.shared.ui.common.glass.AppGlassSource
import com.xzyht.notifyrelay.shared.ui.common.layout.WindowWidthClass
import com.xzyht.notifyrelay.shared.ui.common.layout.windowWidthClassOf
import com.xzyht.notifyrelay.shared.ui.dialog.PairingMode
import com.xzyht.notifyrelay.shared.ui.navigation.LocalHistoryTabRequest
import com.xzyht.notifyrelay.shared.ui.navigation.Navigator
import com.xzyht.notifyrelay.shared.ui.navigation.Route
import com.xzyht.notifyrelay.shared.ui.pages.settings.LocalTabRowLeading
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Snackbar
import top.yukonga.miuix.kmp.basic.SnackbarDefaults
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.SnackbarResult
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassMotion
import top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope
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
    val transitionRunning = LocalNavTransitionScope.current.isRunning
    val mainPort = LocalMainScreenPort.current ?: error("LocalMainScreenPort 未提供")
    // 设备栏在紧凑与中等宽度默认收起：展开为浮在内容之上的侧面弹出面板，由面板自身处理收起
    val devicePanelExpanded = rememberSaveable { mutableStateOf(false) }
    val contentInteraction = remember { MutableInteractionSource() }
    val selectedDevice by GlobalSelectedDeviceHolder.current()
    // 本机电量在组合期内读取，平台侧电量变化可驱动入口按钮重组
    val deviceListPort = LocalDeviceListPort.current
    val miplayPort = MiPlayAudioPortRegistry.current
    val miplayUpdates = miplayPort?.updates
    val miplayState: MiPlayState? by
        (
            if (miplayUpdates != null) {
                miplayUpdates.collectAsState()
            } else {
                remember { mutableStateOf<MiPlayState?>(null) }
            }
        )
    val localBatteryLevel = deviceListPort?.localBatteryLevel() ?: 100
    var searchActive by remember { mutableStateOf(false) }
    var searchFinished by remember { mutableStateOf(false) }
    var extraAudioCount by remember { mutableStateOf(0) }
    var discoveredAudioCount by remember { mutableStateOf(0) }
    var searchGeneration by remember { mutableStateOf(0) }
    val audioSpecialMode = remember { mutableStateOf(false) }
    val pageCoroutineScope = rememberCoroutineScope()
    // 竖屏收起态入口的设备名宽度上限：按钮宽度有限，超出部分在可用宽度内滚动。
    val entryNameMaxWidth = DevicePanelEntryNameWidth
    val localChargingState = deviceListPort?.localChargingState() ?: '0'
    // 设备在线状态与设备列表同一来源；收起态入口只在设备在线时显示电量图标
    val devicePortsProvider = LocalDevicePortsProvider.current ?: error("LocalDevicePortsProvider 未提供")
    val deviceMap by devicePortsProvider.query().devices.collectAsState(initial = emptyMap())
    val deviceStates = remember(deviceMap) { deviceMap.mapValues { it.value.second } }
    val showBanner = mainPort.showAutoStartBanner().value
    val bannerMsg = mainPort.bannerMessage().value
    val deviceListState = rememberDeviceListScreenState()
    // 配对码弹窗挂在页面层，需要的设备管理端口在此取一次；与设备列表内的同一端口同源
    val pairingDeviceManager = remember(devicePortsProvider) { devicePortsProvider.admin() }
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
    // 离开设备互联大页时退出音频设备特例并清理搜索徽标
    LaunchedEffect(selectedTab) {
        if (selectedTab != 1) {
            audioSpecialMode.value = false
            searchGeneration += 1
            searchActive = false
            searchFinished = false
            extraAudioCount = 0
            discoveredAudioCount = 0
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
    AppGlassHost(backgroundColor = colorScheme.background) {
        val barBackdrop = AppGlass.samplingBackdrop()
        CompositionLocalProvider(LocalNavTransitionRunning provides transitionRunning) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                // 布局按窗口宽度分级：屏幕方向只反映握持方式，分屏窗口的宽度由窗口自身决定
                val widthClass = windowWidthClassOf(maxWidth)
                val showBottomBar = widthClass == WindowWidthClass.Compact
                val showRail = !showBottomBar
                val persistentDeviceColumn = widthClass == WindowWidthClass.Expanded
                // 音乐控制页下宽屏常驻设备栏在无发现结果时主动开始一次发现，结果保留供媒体页投送
                LaunchedEffect(persistentDeviceColumn, miplayState?.phase, audioSpecialMode.value) {
                    val port = miplayPort
                    val state = miplayState
                    if (
                        audioSpecialMode.value &&
                        persistentDeviceColumn &&
                        port != null &&
                        port.canSend &&
                        state != null &&
                        state.phase == MiPlayPhase.IDLE &&
                        state.devices.isEmpty()
                    ) {
                        port.startDiscovery()
                        port.refresh()
                    }
                }
                // 进入投送或接收等会话阶段时收起搜索徽标
                LaunchedEffect(miplayState?.phase) {
                    val phase = miplayState?.phase
                    if (phase != null && phase != MiPlayPhase.IDLE && phase != MiPlayPhase.DISCOVERING) {
                        searchGeneration += 1
                        searchActive = false
                        searchFinished = false
                    }
                }
                CompositionLocalProvider(
                    LocalWindowWidthClass provides widthClass,
                    LocalAudioDeviceListSpecialMode provides audioSpecialMode,
                ) {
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
                            // 非紧凑宽度由左侧 rail 承担一级导航。底栏按 miuix 的导航显隐弹簧整块缩放淡出，
                            // 过渡结束后连同玻璃材质一起离开组合，不在场时不再采样与绘制。
                            AnimatedVisibility(
                                visible = showBottomBar,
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
                        // 录制层：只有本页正文进采样源。底栏、侧边设备面板与页内弹窗都在它之外，
                        // 作为兄弟节点读取同一源取景，因此不会让图层在自己内部录自己。
                        AppGlassSource(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .background(colorScheme.background)
                                        .padding(contentPadding),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    // 左侧 rail：紧凑宽度离场，其余落位。固定窄条形态，宽度取 RailWidth。
                                    // 选中项由组件自身的圆角底衬标出，按压反馈与无障碍语义一并由组件提供。
                                    AnimatedVisibility(
                                        visible = showRail,
                                        enter = fadeIn(animationSpec = GlassMotion.navContentFloat()),
                                        exit = fadeOut(animationSpec = GlassMotion.navContentFloat()),
                                    ) {
                                        MainRail(
                                            selectedTab = selectedTab,
                                            onSelect = { index -> navState.select(index) },
                                        )
                                    }
                                    // 二级设备栏：Expand 宽度为常驻侧栏，其余为可收起面板，二者都占 Row 的一列
                                    if (persistentDeviceColumn) {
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
                                                    if (persistentDeviceColumn) {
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
                                            if (!persistentDeviceColumn) {
                                                {
                                                    // 收起态入口复用设备列表的同一套按钮，点击展开设备栏
                                                    val current = selectedDevice
                                                    val searchBadgeActive = audioSpecialMode.value && searchActive
                                                    val searchBadgeFinished = audioSpecialMode.value && searchFinished
                                                    val flashColor =
                                                        if (searchBadgeActive) {
                                                            val infinite = rememberInfiniteTransition(label = "audio-search-flash")
                                                            val color by
                                                                infinite.animateColor(
                                                                    initialValue = Color(0xFFFFC107),
                                                                    targetValue = Color.White,
                                                                    animationSpec =
                                                                        infiniteRepeatable(
                                                                            animation = tween(durationMillis = 450),
                                                                            repeatMode = RepeatMode.Reverse,
                                                                        ),
                                                                    label = "audio-search-flash-color",
                                                                )
                                                            color
                                                        } else {
                                                            Color.Transparent
                                                        }
                                                    Box(modifier = Modifier.widthIn(max = DevicePanelEntryMaxWidth)) {
                                                        DeviceButton(
                                                            device = current,
                                                            selected = true,
                                                            onClick = {
                                                                devicePanelExpanded.value = true
                                                                val port = miplayPort
                                                                val state = miplayState
                                                                if (audioSpecialMode.value && port != null && port.canSend && state != null && state.phase == MiPlayPhase.IDLE) {
                                                                    searchGeneration += 1
                                                                    val generation = searchGeneration
                                                                    searchFinished = false
                                                                    searchActive = true
                                                                    port.startDiscovery()
                                                                    port.refresh()
                                                                    pageCoroutineScope.launch {
                                                                        delay(2_500)
                                                                        if (generation != searchGeneration) return@launch
                                                                        val latest = port.snapshot()
                                                                        val devices = latest.devices
                                                                        val authedIps =
                                                                            pairingDeviceManager
                                                                                .getAuthenticatedDevices()
                                                                                .filter { (_, auth) -> auth.isAccepted }
                                                                                .keys
                                                                                .mapNotNull { uuid -> deviceMap[uuid]?.first?.ip }
                                                                                .toSet()
                                                                        val knownIps =
                                                                            deviceMap.values
                                                                                .map { it.first }
                                                                                .map { it.ip }
                                                                                .toSet()
                                                                        val extra = devices.count { it.ip !in authedIps && it.ip !in knownIps }
                                                                        extraAudioCount = extra
                                                                        discoveredAudioCount = devices.size
                                                                        searchActive = false
                                                                        searchFinished = true
                                                                    }
                                                                }
                                                            },
                                                            batteryLevel = current?.batteryLevel ?: localBatteryLevel,
                                                            chargingState = current?.chargingStatus ?: localChargingState,
                                                            // 本机入口恒在线；选中设备沿用设备列表的在线状态
                                                            isOnline = current?.let { deviceStates[it.uuid] == true } ?: true,
                                                            fillRow = false,
                                                            nameMaxWidth = entryNameMaxWidth,
                                                            colorScheme = colorScheme,
                                                            textStyles = MiuixTheme.textStyles,
                                                        )
                                                        if (searchBadgeActive) {
                                                            Badge(
                                                                modifier = Modifier.align(Alignment.TopEnd),
                                                                containerColor = flashColor,
                                                            )
                                                        } else if (searchBadgeFinished) {
                                                            if (discoveredAudioCount == 0) {
                                                                Badge(
                                                                    modifier = Modifier.align(Alignment.TopEnd),
                                                                    containerColor = Color(0xFFFFC107),
                                                                )
                                                            } else if (extraAudioCount > 0) {
                                                                Text(
                                                                    text = "+" + extraAudioCount,
                                                                    color = BatteryIconConverter.NORMAL_COLOR,
                                                                    modifier = Modifier.align(Alignment.TopEnd),
                                                                )
                                                            } else {
                                                                Badge(
                                                                    modifier = Modifier.align(Alignment.TopEnd),
                                                                    containerColor = BatteryIconConverter.NORMAL_COLOR,
                                                                )
                                                            }
                                                        }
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
                            }
                        }

                        // 收起态展开的设备列表：浮在正文之上的侧面弹出面板，读取同一页面采样源取景。
                        SidePanel(
                            visible = devicePanelExpanded,
                            width = DevicePanelBodyWidth,
                            onDismissRequest = { devicePanelExpanded.value = false },
                        ) {
                            DeviceListScreen(
                                deviceListState,
                                content = deviceListContent,
                            )
                        }

                        // 配对码弹窗挂在页面 Scaffold 层而不是设备列表内：它依赖 Scaffold 的
                        // popup host，挂在 SidePanel 内会被面板边界裁掉，
                        // 表现为弹窗被设备面板遮蔽、无法完成配对。
                        // 已认证集合由设备列表按 deviceMap 变化自取，这里不需要回写。
                        DeviceListPairingCodeDialog(
                            state = deviceListState,
                            deviceManager = pairingDeviceManager,
                            onAuthedUuidsChange = {},
                        )
                        // 删除确认弹窗同样留在页面层：它随设备面板收起会一起离开组合。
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
private class MainNavState(
    private val selectedPageStateHolder: MutableIntState,
) {
    /** 选中页下标的状态，供 Compose 订阅。 */
    val selectedPageState: MutableIntState get() = selectedPageStateHolder

    /** 当前选中的页下标。 */
    val selectedPage: Int get() = selectedPageStateHolder.intValue

    /**
     * 切到指定页。
     *
     * @param target 目标页下标；越界或已是当前页时不动作
     */
    fun select(target: Int) {
        if (target == selectedPage) return
        selectedPageStateHolder.intValue = target
    }
}

/**
 * 创建并记住 [MainNavState]。
 *
 * 选中下标走 [rememberSaveable]：Android 旋转与桌面改窗口尺寸都会重建组合，
 * 保存后回到原来的页签。
 */
@Composable
private fun rememberMainNavState(): MainNavState {
    val selectedPage = rememberSaveable { mutableIntStateOf(0) }
    return remember(selectedPage) { MainNavState(selectedPage) }
}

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
