@file:OptIn(ExperimentalComposeUiApi::class)

package com.xzyht.notifyrelay.desktop

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.log.installLoggerFileSink
import com.xzyht.notifyrelay.core.device.appsync.ChatSendGateway
import com.xzyht.notifyrelay.desktop.device.DesktopDeviceManager
import com.xzyht.notifyrelay.desktop.device.DesktopDevicePortsProvider
import com.xzyht.notifyrelay.desktop.device.DesktopScrcpyScreen
import com.xzyht.notifyrelay.desktop.overlay.feature.DesktopOverlayFeatures
import com.xzyht.notifyrelay.desktop.overlay.scene.OverlaySceneBridge
import com.xzyht.notifyrelay.desktop.platform.DesktopThemePort
import com.xzyht.notifyrelay.desktop.platform.ProvideDesktopExtraPorts
import com.xzyht.notifyrelay.desktop.platform.ProvideDesktopPairingDependencies
import com.xzyht.notifyrelay.desktop.platform.ProvideDesktopUiPorts
import com.xzyht.notifyrelay.desktop.platform.WinBridgeNative
import com.xzyht.notifyrelay.desktop.platform.appslist.AppIcon
import com.xzyht.notifyrelay.desktop.platform.device.DesktopDeviceListPort
import com.xzyht.notifyrelay.desktop.platform.file.DesktopFileDropArea
import com.xzyht.notifyrelay.desktop.platform.file.DesktopLogActions
import com.xzyht.notifyrelay.desktop.platform.file.DesktopMsixUpdater
import com.xzyht.notifyrelay.desktop.platform.file.DesktopShareActivation
import com.xzyht.notifyrelay.desktop.platform.media.DesktopSystemMediaControl
import com.xzyht.notifyrelay.desktop.platform.notification.DesktopNotificationActionPort
import com.xzyht.notifyrelay.desktop.platform.scrcpy.DesktopAdbAutoConnector
import com.xzyht.notifyrelay.desktop.platform.scrcpy.DesktopAdbService
import com.xzyht.notifyrelay.desktop.platform.scrcpy.DesktopScrcpyLauncher
import com.xzyht.notifyrelay.desktop.platform.ui.DesktopAboutAutoLaunch
import com.xzyht.notifyrelay.desktop.platform.ui.DesktopAutoLaunch
import com.xzyht.notifyrelay.desktop.platform.ui.DesktopDeveloperContent
import com.xzyht.notifyrelay.desktop.platform.ui.DesktopOverlayBalanceContent
import com.xzyht.notifyrelay.desktop.platform.ui.DesktopOverlayBatteryContent
import com.xzyht.notifyrelay.desktop.platform.ui.DesktopOverlayClockContent
import com.xzyht.notifyrelay.desktop.platform.ui.DesktopOverlayKeyboardContent
import com.xzyht.notifyrelay.desktop.platform.ui.DesktopOverlayNotificationContent
import com.xzyht.notifyrelay.desktop.platform.ui.DesktopOverlaySettings
import com.xzyht.notifyrelay.desktop.platform.ui.DesktopOverlaySettingsContent
import com.xzyht.notifyrelay.desktop.platform.window.DesktopMainWindow
import com.xzyht.notifyrelay.desktop.platform.window.DesktopSingleInstance
import com.xzyht.notifyrelay.desktop.platform.window.DesktopToastHost
import com.xzyht.notifyrelay.desktop.platform.window.DesktopTray
import com.xzyht.notifyrelay.desktop.platform.window.DesktopWindowController
import com.xzyht.notifyrelay.desktop.platform.window.DesktopWindowPlacement
import com.xzyht.notifyrelay.desktop.platform.window.TrayMirrorDevice
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DeviceChatPort
import com.xzyht.notifyrelay.shared.feature.appslist.viewmodel.remoteFilterViewModel
import com.xzyht.notifyrelay.shared.feature.device.viewmodel.LocalDevicePortsProvider
import com.xzyht.notifyrelay.shared.platform.port.file.TransferState
import com.xzyht.notifyrelay.shared.platform.port.system.ThemeBaseIndex
import com.xzyht.notifyrelay.shared.ui.common.runtime.UpdatePlatform
import com.xzyht.notifyrelay.shared.ui.dialog.ShareTargetDialogHost
import com.xzyht.notifyrelay.shared.ui.navigation.AppNavDisplay
import com.xzyht.notifyrelay.shared.ui.navigation.HistoryTabRequest
import com.xzyht.notifyrelay.shared.ui.navigation.LocalHistoryTabRequest
import com.xzyht.notifyrelay.shared.ui.navigation.LocalNavigator
import com.xzyht.notifyrelay.shared.ui.navigation.Navigator
import com.xzyht.notifyrelay.shared.ui.navigation.Route
import com.xzyht.notifyrelay.shared.ui.navigation.rememberNavigator
import com.xzyht.notifyrelay.shared.ui.navigation.superIslandRoutes
import com.xzyht.notifyrelay.shared.ui.pages.about.AboutScreen
import com.xzyht.notifyrelay.shared.ui.pages.about.DeveloperModeScreen
import com.xzyht.notifyrelay.shared.ui.pages.chat.UIChatTest
import com.xzyht.notifyrelay.shared.ui.pages.clipboard.ClipboardSyncPage
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.DeviceForwardScreen
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.DeviceListTabContent
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.HistoryTabContent
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.LocalDeviceListPort
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.MainScreen
import com.xzyht.notifyrelay.shared.ui.pages.history.LocalNotificationActionPort
import com.xzyht.notifyrelay.shared.ui.pages.media.MusicControlPage
import com.xzyht.notifyrelay.shared.ui.pages.scrcpy.ScrcpyAdvancedPage
import com.xzyht.notifyrelay.shared.ui.pages.scrcpy.ScrcpySettingsPage
import com.xzyht.notifyrelay.shared.ui.pages.settings.SettingsAboutScreen
import com.xzyht.notifyrelay.shared.ui.pages.settings.SettingsAppearanceScreen
import com.xzyht.notifyrelay.shared.ui.pages.settings.SettingsDeveloperModeScreen
import com.xzyht.notifyrelay.shared.ui.pages.settings.SettingsLicensesScreen
import com.xzyht.notifyrelay.shared.ui.pages.settings.SettingsLocalFilterScreen
import com.xzyht.notifyrelay.shared.ui.pages.settings.SettingsOverlayBalanceScreen
import com.xzyht.notifyrelay.shared.ui.pages.settings.SettingsOverlayBatteryScreen
import com.xzyht.notifyrelay.shared.ui.pages.settings.SettingsOverlayClockScreen
import com.xzyht.notifyrelay.shared.ui.pages.settings.SettingsOverlayKeyboardScreen
import com.xzyht.notifyrelay.shared.ui.pages.settings.SettingsOverlayNotificationsScreen
import com.xzyht.notifyrelay.shared.ui.pages.settings.SettingsOverlayScreen
import com.xzyht.notifyrelay.shared.ui.pages.settings.SettingsRemoteFilterScreen
import com.xzyht.notifyrelay.shared.ui.pages.settings.SettingsScreen
import dev.nucleusframework.darkmodedetector.isSystemInDarkMode
import github.xzynine.checkupdata.CheckUpdateManager
import github.xzynine.checkupdata.download.SystemDownloader
import github.xzynine.checkupdata.model.ReleaseInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.swing.Swing
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.awt.Frame
import java.awt.Window
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import javax.swing.SwingUtilities
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds

/** 等待窗口尺寸就绪的上限。 */
private const val MAX_WAIT_WINDOW_SIZE_MS = 1200

/** 等待窗口尺寸就绪的轮询间隔。 */
private const val WINDOW_SIZE_POLL_MS = 16L

/** 首次启动时的默认窗口宽度。 */
private const val DEFAULT_WINDOW_WIDTH = 900

/** 首次启动时的默认窗口高度。 */
private const val DEFAULT_WINDOW_HEIGHT = 640

/**
 * 补齐可分发镜像的原生库搜索路径。
 *
 * 应用镜像把 Rust 动态库放在 resources 目录，`compose.application.resources.dir`
 * 在开发运行与镜像运行时都指向该目录；已显式配置库路径时不再覆盖。
 */
private fun applyDistributionLibraryPath() {
    val resourcesDir = System.getProperty("compose.application.resources.dir").orEmpty()
    if (resourcesDir.isEmpty()) return
    val separator = File.pathSeparator
    for (key in listOf("jna.library.path", "java.library.path")) {
        val current = System.getProperty(key).orEmpty()
        if (current.split(separator).any { it == resourcesDir }) continue
        val merged = if (current.isEmpty()) resourcesDir else current + separator + resourcesDir
        System.setProperty(key, merged)
    }
}

/** 桌面端入口。 */
fun main(args: Array<String>) {
    applyDistributionLibraryPath()

    // 应用标识：未用 Nucleus 插件打包时由系统属性提供，供系统媒体中心与自启解析 AUMID
    System.setProperty("nucleus.app.id", "notifyrelay.desktop")
    System.setProperty("nucleus.app.name", "NotifyRelay")
    System.setProperty("nucleus.app.aumid", "NotifyRelay.Desktop")

    // 日志文件通道先于一切业务逻辑安装：启动早期的失败原因也要能落盘。
    // 目录与数据层一致（~/.notifyrelay），便于整体打包取证。
    installLoggerFileSink(
        File(System.getProperty("user.home"), ".notifyrelay/logs").absolutePath,
    )
    // 原生日志回调紧跟文件通道安装：两端的 Rust 库共用同一全局 logger，
    // 安装后所有记录都经平台 Logger 落盘
    WinBridgeNative
        .installLogger()

    // 共享目标激活：入口程序把共享路径作为启动参数转交，先于其它业务取出
    val sharedPaths =
        DesktopShareActivation
            .pathsOf(args)

    // 单实例：已有实例在运行时把本次共享路径转交过去并退出，
    // 避免多进程共用同一份数据与端口
    if (!DesktopSingleInstance
            .acquire(sharedPaths)
    ) {
        Logger
            .i("DesktopSingle", "已有实例在运行，已请求其显示窗口")
        return
    }

    // 开机自启后端在后台预加载（首次加载会 dlopen 原生库，避免阻塞界面）
    Thread({
        DesktopAutoLaunch
            .preload()
    }, "desktop-autolaunch")
        .apply {
            isDaemon = true
        }.start()

    // 数据层先初始化：偏好、历史等公共端 UI 均经 Storage 与端口读取
    DataLayerDesktop.initialize()

    // Rust 核心自检：确认 JNA 能加载本机动态库
    println("[核心自检] " + CoreSelfCheck.run())

    // adb 常驻服务先于设备管理启动：设备上线事件与握手都要经它建立无线 adb。
    // 与 Windows 端开机即启动 adb server 并常驻监控同口径
    DesktopAdbService.start()

    // 设备管理先于 UI 创建：列表页依赖 core 的设备快照
    val deviceManager = DesktopDeviceManager()
    deviceManager.start()

    // 通知历史、应用列表与图标的请求链路均取该管理器（与 Android 的 scanDeviceList 同口径）
    DataLayerDesktop.registerDeviceManager(deviceManager)

    // adb 自动无线连接按设备 UUID 取 IP：设备快照是桌面端唯一的寻址来源
    DesktopAdbAutoConnector.setIpProvider { uuid -> deviceManager.ipOf(uuid) }

    // 窗口图标由 :shared 的矢量图标即时栅格化（与 Android 共用同一份资源）
    val iconImages =
        runCatching {
            AppIcon
                .images()
        }.getOrDefault(emptyList())

    application {
        // 主窗口状态：上次的非最大化矩形与最大化标记，启动时还原、退出时保存
        val savedBounds = remember { DesktopWindowPlacement.loadBounds() }
        val savedMaximized = remember { DesktopWindowPlacement.loadMaximized() }
        val mainWindow = remember { mutableStateOf<Window?>(null) }
        val mainMaximized = remember { mutableStateOf(savedMaximized) }

        // 窗口与托盘：关闭按钮隐藏窗口，托盘菜单负责显隐与退出
        val windowController =
            remember {
                DesktopWindowController {
                    // 退出前落盘窗口状态：最大化时保留最大化标记与还原尺寸
                    mainWindow.value?.let { window ->
                        if (!mainMaximized.value) {
                            DesktopWindowPlacement.saveBounds(window.bounds)
                        }
                    }
                    DesktopWindowPlacement.saveMaximized(mainMaximized.value)
                    deviceManager.stopPowerMonitor()
                    DesktopAdbService.stop()
                    DataLayerDesktop.clipboardSync?.stop()
                    DataLayerDesktop.mediaControl?.poller?.stop()
                    DataLayerDesktop.localNotificationRelay?.stop()
                    DesktopSystemMediaControl
                        .stop()
                    exitApplication()
                }
            }

        // 托盘：原生图标与原生右键菜单，左键单击显示主窗口。
        // 镜像设备与设备镜像页共用同一后端启动路径，设备集合取 core 在线设备缓存
        DesktopTray(
            tooltip = "NotifyRelay",
            onShowWindow = { windowController.showWindow() },
            onExit = { windowController.exit() },
            mirrorDevices = {
                deviceManager
                    .mirrorDevices()
                    .map { device ->
                        TrayMirrorDevice(
                            uuid = device.record.uuid,
                            displayName = device.record.displayName,
                            adbConnected = device.adbConnected,
                        )
                    }
            },
            onMirrorDevice = { device ->
                // 与设备镜像页同一后端；菜单构建后设备可能已离线，取不到时给出提示
                val record =
                    deviceManager
                        .mirrorDevices()
                        .firstOrNull { it.record.uuid == device.uuid }
                        ?.record
                if (record == null) {
                    DesktopToastHost.show(
                        device.displayName + " 已离线，无法投屏",
                        DesktopToastHost.Duration.LONG,
                    )
                } else {
                    DesktopScrcpyLauncher.launch(
                        deviceUuid = record.uuid,
                        deviceName = record.displayName,
                        deviceIp = record.ip,
                    )
                }
            },
            onConnectDevice = { device ->
                // 未连 adb：先尝试建联，连接结果回落到下一轮菜单刷新
                val record =
                    deviceManager
                        .mirrorDevices()
                        .firstOrNull { it.record.uuid == device.uuid }
                        ?.record
                if (record == null) {
                    DesktopToastHost.show(
                        device.displayName + " 已离线",
                        DesktopToastHost.Duration.LONG,
                    )
                } else {
                    DesktopToastHost.show(
                        "正在连接 " + record.displayName,
                        DesktopToastHost.Duration.SHORT,
                    )
                    Thread(
                        { deviceManager.connectAdbFor(record.uuid, record.ip) },
                        "tray-adb-connect",
                    ).apply {
                        isDaemon = true
                        start()
                    }
                }
            },
        )

        // 重复启动时的窗口唤起：报文来自监听线程，需投递到事件线程
        LaunchedEffect(windowController) {
            DesktopSingleInstance.onActivate = { paths ->
                SwingUtilities.invokeLater {
                    windowController.showWindow()
                    // 二次启动可能夹带共享批次：主实例直接登记待发送
                    if (paths.isNotEmpty()) {
                        DesktopToastHost.show(
                            "收到 " + paths.size + " 个待发送文件，请选择目标设备",
                            DesktopToastHost.Duration.SHORT,
                        )
                        DataLayerDesktop.fileShare?.sharePaths(paths)
                    }
                }
            }
            // 首个实例也可能由共享面板启动：启动时直接把批次交给文件通道
            if (sharedPaths.isNotEmpty()) {
                DataLayerDesktop.fileShare?.sharePaths(sharedPaths)
            }
        }

        // 叠加层：媒体卡/超级岛/弹幕与扩展点浮窗。
        // 本机不再创建无边框置顶窗口，内容只经矢量场景服务推给 Gamebar 小组件。
        // 总开关关闭时不启动任何相关服务
        val overlayEnabled = DesktopOverlaySettings.enabled
        if (overlayEnabled) {
            // 矢量场景服务：把叠加层内容录成 SVG 推给 Gamebar 小组件。
            // 无客户端订阅时不录制，因此开启本服务本身不产生额外开销
            val sceneBridge =
                remember {
                    OverlaySceneBridge()
                }
            DisposableEffect(sceneBridge) {
                sceneBridge.start()
                onDispose { sceneBridge.close() }
            }

            // 扩展点数据源（余额 / 设备电池 / 键盘 / 时间）：按各自开关启动
            val features =
                remember {
                    DesktopOverlayFeatures()
                }
            DisposableEffect(features) {
                features.start()
                onDispose { features.close() }
            }
        } else {
            Logger
                .i("DesktopOverlay", "叠加层总开关关闭，不启动场景服务与扩展点")
        }

        // 主题：索引经 ThemePort 持久化，跟随系统时读取系统深浅色
        val themePort = DesktopThemePort
        val themeIndex = remember { mutableIntStateOf(themePort.currentIndex()) }

        DisposableEffect(themePort) {
            val listener: (Int) -> Unit = { themeIndex.intValue = it }
            themePort.addListener(listener)
            onDispose { themePort.removeListener(listener) }
        }

        val darkTheme =
            when (themeIndex.intValue) {
                ThemeBaseIndex.LIGHT -> false
                ThemeBaseIndex.DARK -> true
                else -> isSystemInDarkMode()
            }

        // 还原上次的窗口矩形（裁剪到屏幕内）；没有记录时首次启动居中
        val restoredBounds = remember { savedBounds?.let { DesktopWindowPlacement.clampToScreen(it) } }
        val windowDensity = LocalDensity.current
        val windowState =
            rememberWindowState(
                placement = WindowPlacement.Floating,
                position =
                    restoredBounds?.let {
                        with(windowDensity) { WindowPosition.Absolute(it.x.toDp(), it.y.toDp()) }
                    } ?: WindowPosition(Alignment.Center),
                width = restoredBounds?.let { with(windowDensity) { it.width.toDp() } } ?: DEFAULT_WINDOW_WIDTH.dp,
                height = restoredBounds?.let { with(windowDensity) { it.height.toDp() } } ?: DEFAULT_WINDOW_HEIGHT.dp,
            )

        // 主题在窗口外层提供，窗口背景与标题栏读同一份 MiuixTheme
        DesktopMainWindow(
            darkTheme = darkTheme,
            state = windowState,
            onCloseRequest = { windowController.onCloseRequest() },
            title = "NotifyRelay",
            icon =
                iconImages
                    .minByOrNull { abs(it.getWidth(null) - 32) }
                    ?.let { img ->
                        remember(img) {
                            img.toComposeImageBitmap()
                        }
                    },
            onMaximizedChanged = { maximized ->
                mainMaximized.value = maximized
                DesktopWindowPlacement.saveMaximized(maximized)
            },
            onGeometrySettled = { bounds ->
                if (!mainMaximized.value) {
                    DesktopWindowPlacement.saveBounds(bounds)
                }
            },
        ) {
            LaunchedEffect(window) {
                // 窗口的 AWT 操作必须离开组合提交所在的 FlushCoroutineDispatcher：
                // setVisible/setSize 会同步触发 SkiaLayer 重排并回调 FrameRecomposer.performFrame，
                // 在 flush 蹦床内部嵌套 flush 会把同一个 DispatchedTask 派发两次。
                withContext(Dispatchers.Swing) {
                    windowController.bindWindow(window)
                    mainWindow.value = window
                    window.setIconImages(iconImages)
                    Logger.i(
                        "DesktopWindow",
                        "窗口状态: 矩形=" + restoredBounds + " 最大化=" + savedMaximized,
                    )
                    // 先把还原矩形落到窗口上：Compose 的窗口状态要晚一拍才生效，
                    // 若此时以 0×0 显示，系统会把窗口当作最小化处理
                    if (restoredBounds != null) {
                        window.bounds = restoredBounds
                    } else {
                        window.setSize(DEFAULT_WINDOW_WIDTH, DEFAULT_WINDOW_HEIGHT)
                        window.setLocationRelativeTo(null)
                    }
                    // 最大化交给 WindowState：与标题栏按钮走同一条路径，避免两套最大化实现
                    if (savedMaximized) {
                        windowState.placement = WindowPlacement.Maximized
                    }
                    // 等窗口拿到非零尺寸后再显示，避免零尺寸窗口被系统当作最小化
                    var waitedMs = 0
                    while (window.width <= 0 || window.height <= 0) {
                        if (waitedMs >= MAX_WAIT_WINDOW_SIZE_MS) break
                        delay(WINDOW_SIZE_POLL_MS.milliseconds)
                        waitedMs += WINDOW_SIZE_POLL_MS.toInt()
                    }
                    // 清除可能的最小化标记并显示、前置
                    window.extendedState = window.extendedState and
                        Frame.ICONIFIED
                            .inv()
                    window.isVisible = true
                    window.toFront()
                    window.requestFocus()
                    Logger.i(
                        "DesktopWindow",
                        "窗口已显示: " + window.bounds + " 状态=" + window.extendedState,
                    )
                    // 剪贴板同步：默认开启；窗口就绪后才能取到 HWND 注册系统剪贴板事件
                    DataLayerDesktop.clipboardSync?.start(windowController.nativeHandle())
                    // 媒体会话读取：原生桥只提供读取接口，按固定间隔取快照
                    DataLayerDesktop.mediaControl?.poller?.start()
                    // 本机通知采集：WinRT 桥轮询，新增通知经公共网关转发
                    DataLayerDesktop.localNotificationRelay?.start()
                }
            }

            val actionPort = remember { DesktopNotificationActionPort() }
            val deviceListPort = remember { DesktopDeviceListPort() }
            val devicePortsProvider = remember { DesktopDevicePortsProvider(deviceManager) }
            val navigator = rememberNavigator(Route.Main)
            // 宿主持有的切页请求：MainScreen 与历史页共用同一实例
            val historyTabRequest =
                remember {
                    HistoryTabRequest()
                }
            // 桌面端无 Activity，需自行提供 ViewModelStoreOwner 供 viewModel() 使用
            val viewModelStoreOwner =
                remember {
                    object : ViewModelStoreOwner {
                        override val viewModelStore = ViewModelStore()
                    }
                }

            // 分享确认发送后切到历史大页的「文件传输」子页：进度、方向与失败原因都在那里
            LaunchedEffect(historyTabRequest) {
                var seen = DataLayerDesktop.fileShare?.sentCount?.value ?: 0
                DataLayerDesktop.fileShare?.sentCount?.collect { count ->
                    if (count > seen) {
                        seen = count
                        navigator.popUntil { it is Route.Main }
                        historyTabRequest.request(HistoryTabRequest.FILE_TRANSFERS)
                    }
                }
            }

            // 发起失败只在端口上留一次错误码：桌面端没有主界面 Activity，用提示条告知
            LaunchedEffect(navigator) {
                DataLayerDesktop.fileShare?.sendError?.collect { message ->
                    if (message.isNullOrBlank()) return@collect
                    DesktopToastHost.show(
                        "发送失败：" + message,
                        DesktopToastHost.Duration.LONG,
                    )
                    DataLayerDesktop.fileShare?.clearSendError()
                }
            }

            // 对端发来文件时提示一次：桌面端常驻托盘，用户可能不在传输页
            LaunchedEffect(navigator) {
                DataLayerDesktop.fileShare?.inboundEvents?.collect { item ->
                    val text =
                        when (item.state) {
                            TransferState.COMPLETED -> "已接收 " + item.fileName
                            TransferState.FAILED -> "接收失败 " + item.fileName
                            else -> "正在接收 " + item.fileName
                        }
                    DesktopToastHost.show(
                        text,
                        DesktopToastHost.Duration.SHORT,
                    )
                }
            }

            CompositionLocalProvider(LocalViewModelStoreOwner provides viewModelStoreOwner) {
                ProvideDesktopUiPorts(showWindow = { windowController.showWindow() }) {
                    ProvideDesktopExtraPorts(onFinish = { windowController.hideWindow() }) {
                        // 配对依赖：配对对话框与设备列表共用同一个握手等待器实例
                        ProvideDesktopPairingDependencies(deviceManager.handshakeWaiters) {
                            CompositionLocalProvider(
                                LocalNotificationActionPort provides actionPort,
                                LocalDeviceListPort provides deviceListPort,
                                LocalDevicePortsProvider provides devicePortsProvider,
                                LocalNavigator provides navigator,
                                LocalHistoryTabRequest provides historyTabRequest,
                            ) {
                                // 开源许可页读取构建期生成的 classpath 资源
                                ProvideDesktopGuideResources {
                                    // 窗口级拖放：拖入文件即进入同一条文件通道待发送批次
                                    DesktopFileDropArea(
                                        onFiles = { paths ->
                                            DataLayerDesktop.fileShare?.sharePaths(paths)
                                            windowController.showWindow()
                                        },
                                    ) {
                                        DesktopRoot(
                                            navigator = navigator,
                                            devicePortsProvider = devicePortsProvider,
                                            onQuit = { windowController.exit() },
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
}

/**
 * 桌面端导航根：复用公共端 [MainScreen] 与各子页。
 *
 * 屏幕镜像在桌面端只接配置页与高级页：投屏走外部 scrcpy 可执行文件，会话端口由
 * DesktopScrcpySessionPort 提供，设备页与全屏页不挂载。超级岛不接线，对应槽位给出空内容。
 */
@Composable
private fun DesktopRoot(
    navigator: Navigator,
    devicePortsProvider: DesktopDevicePortsProvider,
    onQuit: () -> Unit,
) {
    // 全局提示承载：桌面端 Toast 经此 Snackbar 展示（任意线程入队）
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarHostState) {
        DesktopToastHost.messages.collect { message ->
            snackbarHostState.showSnackbar(
                message = message.text,
                duration =
                    when (message.duration) {
                        // Miuix 的 Short 约 4s、Long 约 10s，对桌面端偏长，改用自定义时长
                        DesktopToastHost.Duration.SHORT -> SnackbarDuration.Custom(DesktopToastHost.SHORT_MILLIS)
                        DesktopToastHost.Duration.LONG -> SnackbarDuration.Custom(DesktopToastHost.LONG_MILLIS)
                    },
            )
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MiuixTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { paddingValues ->
        ShareTargetDialogHost(
            queryPort = devicePortsProvider.query(),
        )
        AppNavDisplay(
            navigator = navigator,
            modifier = Modifier.padding(paddingValues),
        ) {
            entry<Route.Main> {
                MainScreen(
                    navigator = navigator,
                    deviceListContent = { args -> DeviceListTabContent(args) },
                    historyContent = {
                        HistoryTabContent(navigator) {
                            UIChatTest(
                                deviceManager = devicePortsProviderChatPort(devicePortsProvider),
                                onSendMessage = { input -> sendChatMessage(devicePortsProvider, input) },
                            )
                        }
                    },
                    forwardContent = {
                        DeviceForwardScreen(
                            filterViewModel = remoteFilterViewModel(),
                            clipboardSync = { ClipboardSyncPage() },
                            musicControl = { MusicControlPage() },
                            scrcpyScreen = { deviceInfo, _ -> DesktopScrcpyScreen(deviceInfo) },
                        )
                    },
                    settingsContent = { SettingsScreen(showOverlayEntry = true) },
                )
            }
            entry<Route.SettingsRemoteFilter> { SettingsRemoteFilterScreen() }
            entry<Route.SettingsLocalFilter> { SettingsLocalFilterScreen() }
            superIslandRoutes(navigator)
            entry<Route.SettingsDeveloperMode> {
                SettingsDeveloperModeScreen {
                    DeveloperModeScreen(desktopExtraContent = { DesktopDeveloperContent() })
                }
            }
            entry<Route.SettingsAbout> {
                SettingsAboutScreen {
                    val versionName = BuildInfo.VERSION_NAME
                    val updateManager =
                        remember {
                            CheckUpdateManager(DesktopMsixUpdater.cacheRoot().absolutePath)
                        }
                    // 更新编排与界面均来自 :shared，桌面端只提供 MSIX 的筛选、下载与安装
                    val updatePlatform =
                        remember {
                            object : UpdatePlatform {
                                override val currentVersion: String = versionName

                                override fun manager(): CheckUpdateManager = updateManager

                                override fun assetFilter(): (ReleaseInfo.ReleaseAsset) -> Boolean = { asset -> asset.name.endsWith(".msix", ignoreCase = true) }

                                override fun download(
                                    release: ReleaseInfo,
                                    proxyUrl: String,
                                ): SystemDownloader.DownloadResult = updateManager.downloadRelease(release, proxyUrl, assetFilter())
                            }
                        }
                    val iconBitmap =
                        remember {
                            DesktopLogActions
                                .appIcon()
                                ?.let {
                                    Image
                                        .makeFromEncoded(
                                            ByteArrayOutputStream()
                                                .also { bos ->
                                                    ImageIO.write(it, "png", bos)
                                                }.toByteArray(),
                                        ).toComposeImageBitmap()
                                }
                        }
                    AboutScreen(
                        versionSummary = "版本 " + versionName,
                        appIcon = iconBitmap,
                        updatePlatform = updatePlatform,
                        onOpenDirectory = {
                            DesktopLogActions
                                .openDirectory()
                        },
                        onExport = {
                            DesktopLogActions
                                .exportArchive()
                        },
                        autoLaunchSlot = { DesktopAboutAutoLaunch() },
                        onDownloaded = { result -> installMsix(result.fileName, versionName, onQuit) },
                        onOpenLicenses = { navigator.push(Route.SettingsLicenses) },
                    )
                }
            }
            entry<Route.SettingsLicenses> { SettingsLicensesScreen() }
            entry<Route.SettingsAppearance> { SettingsAppearanceScreen() }
            entry<Route.SettingsOverlay> {
                SettingsOverlayScreen { DesktopOverlaySettingsContent() }
            }
            entry<Route.SettingsOverlayNotifications> {
                SettingsOverlayNotificationsScreen { DesktopOverlayNotificationContent() }
            }
            entry<Route.SettingsOverlayBalance> {
                SettingsOverlayBalanceScreen { DesktopOverlayBalanceContent() }
            }
            entry<Route.SettingsOverlayBattery> {
                SettingsOverlayBatteryScreen { DesktopOverlayBatteryContent() }
            }
            entry<Route.SettingsOverlayKeyboard> {
                SettingsOverlayKeyboardScreen { DesktopOverlayKeyboardContent() }
            }
            entry<Route.SettingsOverlayClock> {
                SettingsOverlayClockScreen { DesktopOverlayClockContent() }
            }
            entry<Route.SettingsScrcpy> { ScrcpySettingsPage() }
            entry<Route.ScrcpyAdvanced> { ScrcpyAdvancedPage() }
        }
    }
}

/**
 * 安装已下载的 MSIX 包。
 *
 * 下载由 :shared 的更新编排完成，本函数只负责拉起安装脚本并在成功后退出应用：
 * 镜像里的原生库被占用，脚本必须等本进程退出后才能卸载旧包。
 *
 * @param fileName 下载器落盘的文件名
 * @param versionName 当前版本，仅用于日志
 * @param onQuit 退出应用；由主线程执行，与托盘「退出」同一条清理路径
 */
private fun installMsix(
    fileName: String,
    versionName: String,
    onQuit: () -> Unit,
) {
    Logger.i("DesktopUpdate", "开始安装 " + fileName + "（当前 " + versionName + "）")
    val msix = DesktopMsixUpdater.downloadedFile(fileName)
    DesktopToastHost.show("下载完成，正在安装", DesktopToastHost.Duration.LONG)
    if (DesktopMsixUpdater.install(msix)) {
        SwingUtilities.invokeLater(onQuit)
    } else {
        DesktopToastHost.show("安装失败，请手动安装 " + msix.absolutePath, DesktopToastHost.Duration.LONG)
    }
}

/** 构造桌面端聊天端口。 */
private fun devicePortsProviderChatPort(provider: DesktopDevicePortsProvider): DeviceChatPort = provider.chat()

/** 发送聊天测试消息：报文构造与入队由公共网关承担。 */
private fun sendChatMessage(
    provider: DesktopDevicePortsProvider,
    message: String,
) {
    ChatSendGateway.sendChatMessage(
        localPackageName = "com.xzyht.notifyrelay.desktop",
        message = message,
        deviceManager = provider.message(),
    )
}
