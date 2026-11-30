package notifyrelay.shared.ui.pages.scrcpy

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import notifyrelay.data.config.ScrcpyDefaults
import notifyrelay.data.config.ScrcpySettings
import notifyrelay.domain.feature.device.model.SelectedDeviceInfo
import notifyrelay.shared.ui.common.AppPageLazyColumn
import notifyrelay.shared.ui.common.SectionSmallTitle
import notifyrelay.shared.ui.common.UiSpacing
import notifyrelay.shared.ui.navigation.LocalNavigator
import notifyrelay.shared.ui.navigation.Route
import notifyrelay.shared.ui.port.LocalScrcpySessionPort
import notifyrelay.shared.ui.port.LocalScrcpySettingsPort
import notifyrelay.shared.ui.port.LocalToastPort
import notifyrelay.shared.ui.port.ScrcpyEndpoint
import notifyrelay.shared.ui.port.ScrcpySessionPort
import notifyrelay.shared.ui.screen.GlobalSelectedDeviceHolder
import notifyrelay.shared.ui.screen.ScrcpySessionHolder
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference

/** 自动重连的重试间隔（毫秒）。 */
private const val AUTO_RECONNECT_INTERVAL_MS = 1_500L

/** 连接巡检间隔（毫秒）。 */
private const val KEEPALIVE_INTERVAL_MS = 3_000L

/** 事件日志保留条数。 */
private const val EVENT_LOG_LINES = ScrcpyDefaults.EVENT_LOG_LINES

/**
 * 屏幕镜像设备页。
 *
 * 选中设备后连接 ADB、配对无线调试并启动投屏；会话状态、能力标志与事件日志在本页内维护，
 * 实际连接、配对与会话控制经 [ScrcpySessionPort] 交给平台实现。
 *
 * 页面不持有原生对象；未连接时只展示设备卡与配对入口。
 */
@Composable
fun ScrcpyDevicePage(selectedDeviceInfo: SelectedDeviceInfo? = null) {
    val navigator = LocalNavigator.current
    val sessionPort =
        LocalScrcpySessionPort.current
            ?: error("LocalScrcpySessionPort 未提供")
    val settingsPort =
        LocalScrcpySettingsPort.current
            ?: error("LocalScrcpySettingsPort 未提供")
    val toast = LocalToastPort.current
    val scope = rememberCoroutineScope()

    val selectedDevice by GlobalSelectedDeviceHolder.current()
    val deviceUuid = selectedDevice?.uuid
    // PC 设备不能作为投屏目标；null 表示当前选中本机
    val deviceType = selectedDeviceInfo?.deviceType
    var settings by remember(deviceUuid, settingsPort) { mutableStateOf(settingsPort.load(deviceUuid)) }

    var adbConnected by rememberSaveable { mutableStateOf(false) }
    var adbConnecting by rememberSaveable { mutableStateOf(false) }
    var busy by rememberSaveable { mutableStateOf(false) }
    var statusLine by rememberSaveable { mutableStateOf("未连接") }
    var connectedDeviceLabel by rememberSaveable { mutableStateOf("未连接") }
    var audioSupported by rememberSaveable { mutableStateOf(true) }
    var sessionStarted by remember { mutableStateOf(false) }
    var showPairDialog by remember { mutableStateOf(false) }
    var eventLog by remember { mutableStateOf(emptyList<String>()) }
    val endpoint =
        selectedDevice?.let {
            ScrcpyEndpoint(it.ip, if (it.port > 0) it.port else ScrcpyDefaults.ADB_PORT)
        }

    fun log(message: String) {
        eventLog = (listOf(message) + eventLog).take(EVENT_LOG_LINES)
    }

    fun update(next: ScrcpySettings) {
        settings = next
        settingsPort.save(deviceUuid, next)
    }

    LaunchedEffect(sessionPort) {
        adbConnected = sessionPort.isAdbConnected()
        sessionStarted = sessionPort.isSessionRunning()
        ScrcpySessionHolder.running = sessionStarted
        if (adbConnected) statusLine = "已连接"
    }

    // 连接巡检：断开后停止投屏并复位状态
    LaunchedEffect(adbConnected, endpoint) {
        if (!adbConnected) return@LaunchedEffect
        val current = endpoint ?: return@LaunchedEffect
        while (adbConnected) {
            delay(KEEPALIVE_INTERVAL_MS)
            if (sessionPort.keepAlive()) continue
            sessionPort.stopSession()
            sessionPort.disconnect()
            sessionStarted = false
            ScrcpySessionHolder.running = false
            adbConnected = false
            statusLine = "ADB 连接断开"
            log("ADB 长连接中断：" + current.host + ":" + current.port)
            toast.short("ADB 连接中断")
            break
        }
    }

    // 自动重连：仅在未连接且开关打开时工作
    LaunchedEffect(adbConnected, settings.adbAutoReconnectPairedDevice, settings.adbMdnsLanDiscoveryEnabled) {
        if (adbConnected || !settings.adbAutoReconnectPairedDevice) return@LaunchedEffect
        while (!adbConnected && settings.adbAutoReconnectPairedDevice) {
            val discovered = sessionPort.discoverConnectPort(settings.adbMdnsLanDiscoveryEnabled)
            if (discovered == null) {
                delay(AUTO_RECONNECT_INTERVAL_MS)
                continue
            }
            val connected = sessionPort.connect(discovered)
            adbConnected = connected
            if (connected) {
                statusLine = discovered.host + ":" + discovered.port
                log("ADB 自动重连成功：" + discovered.host + ":" + discovered.port)
            } else {
                delay(AUTO_RECONNECT_INTERVAL_MS)
            }
        }
    }

    fun connect(current: ScrcpyEndpoint) {
        if (adbConnecting) return
        scope.launch {
            adbConnecting = true
            busy = true
            val connected = sessionPort.connect(current)
            adbConnected = connected
            adbConnecting = false
            busy = false
            if (connected) {
                statusLine = current.host + ":" + current.port
                val capabilities = sessionPort.deviceCapabilities()
                connectedDeviceLabel = capabilities?.model ?: current.host
                audioSupported = capabilities?.supportsAudio ?: true
                log("ADB 已连接：" + connectedDeviceLabel)
                toast.short("ADB 已连接")
            } else {
                statusLine = "ADB 连接失败"
                log("ADB 连接失败：" + current.host + ":" + current.port)
                toast.short("ADB 连接失败")
            }
        }
    }

    fun disconnect() {
        scope.launch {
            busy = true
            sessionPort.stopSession()
            sessionPort.disconnect()
            adbConnected = false
            sessionStarted = false
            ScrcpySessionHolder.running = false
            statusLine = "未连接"
            connectedDeviceLabel = "未连接"
            busy = false
            log("ADB 已断开")
            toast.short("ADB 已断开")
        }
    }

    fun startSession() {
        if (busy) return
        scope.launch {
            busy = true
            val started = runCatching { sessionPort.startSession(settings) }.getOrDefault(false)
            sessionStarted = started
            ScrcpySessionHolder.running = started
            busy = false
            if (started) {
                log("投屏已启动")
            } else {
                log("投屏启动失败")
                toast.short("投屏启动失败")
            }
        }
    }

    fun stopSession() {
        if (busy) return
        scope.launch {
            busy = true
            sessionPort.stopSession()
            sessionStarted = false
            ScrcpySessionHolder.running = false
            busy = false
            log("投屏已停止")
            toast.short("投屏已停止")
        }
    }

    fun pair(
        host: String,
        port: String,
        code: String,
    ) {
        val portValue = port.toIntOrNull() ?: return
        scope.launch {
            busy = true
            val ok = sessionPort.pair(host, portValue, code)
            busy = false
            log(if (ok) "配对成功" else "配对失败")
            toast.short(if (ok) "配对成功" else "配对失败")
        }
    }

    val snapshot = if (sessionStarted) sessionPort.sessionSnapshot() else null
    val currentDevice = selectedDevice

    AppPageLazyColumn(contentPadding = PaddingValues(0.dp), scrollBehavior = null) {
        item {
            ScrcpyStatusCard(
                statusLine = statusLine,
                adbConnected = adbConnected,
                snapshot = snapshot,
                connectedDeviceLabel = connectedDeviceLabel,
                selectedDevice = currentDevice,
            )
        }

        if (currentDevice != null) {
            // PC 设备没有可通过 adb 投屏的显示端，条目保留但动作禁用
            val isPcDevice = deviceType == "pc"
            item {
                ScrcpyDeviceTile(
                    device = currentDevice,
                    actionText =
                        when {
                            isPcDevice -> "无法连接"
                            adbConnected -> "断开"
                            else -> "连接"
                        },
                    actionEnabled = !isPcDevice && !busy && !adbConnecting,
                    actionInProgress = adbConnecting,
                    onContentClick = { toast.short(if (isPcDevice) "PC 设备无法连接" else "点击连接按钮可连接设备") },
                    onAction = {
                        if (isPcDevice) {
                            toast.short("PC 设备无法连接")
                        } else if (adbConnected) {
                            disconnect()
                        } else {
                            endpoint?.let { connect(it) }
                        }
                    },
                    onLongClick = {
                        if (isPcDevice) {
                            toast.short("PC 设备无法连接")
                        } else {
                            val current = endpoint
                            if (current != null) {
                                val ok = sessionPort.createPinnedShortcut(current, currentDevice.displayName)
                                log(if (ok) "已创建桌面快捷方式" else "创建快捷方式失败")
                                toast.short(if (ok) "已创建快捷方式" else "创建快捷方式失败")
                            }
                        }
                    },
                )
            }
        } else {
            // 选中项为空表示当前是本机，投屏依赖另一台可寻址设备
            item {
                SectionSmallTitle("当前为本机")
                Text(
                    text = "请在设备列表中选择一台非本机、非 PC 的设备",
                    modifier = Modifier.padding(horizontal = UiSpacing.PageHorizontal),
                )
            }
        }

        if (!adbConnected) {
            item {
                SectionSmallTitle("无线配对")
                Card {
                    ArrowPreference(
                        title = "使用配对码配对设备",
                        summary = "使用六位数的配对码配对新设备",
                        enabled = !busy,
                        onClick = { showPairDialog = true },
                    )
                    if (deviceUuid == null) {
                        ScrcpyCardHint("配对不依赖选中的设备；配对后可在设备列表中连接该设备")
                    }
                }
            }
        }

        if (adbConnected) {
            item {
                ScrcpyConfigPanel(
                    settings = settings,
                    onSettingsChange = { update(it) },
                    audioSupported = audioSupported,
                    busy = busy,
                    sessionStarted = sessionStarted,
                    onOpenAdvanced = { navigator.push(Route.ScrcpyAdvanced) },
                    hasFullscreen = sessionPort.hasFullscreen(),
                    onStartSession = { startSession() },
                    onOpenFullscreen = {
                        // 全屏控制页自带会话，启动与停止由它负责
                        endpoint?.let { current ->
                            sessionPort.openFullscreen(current, currentDevice?.displayName ?: connectedDeviceLabel, settings)
                        }
                    },
                    onStop = { stopSession() },
                )
            }
        }

        if (eventLog.isNotEmpty()) {
            item { ScrcpyLogsPanel(eventLog) }
        }

        item { Spacer(Modifier.height(UiSpacing.BottomContent)) }
    }

    if (showPairDialog) {
        ScrcpyPairingDialog(
            show = true,
            enabled = !busy,
            autoDiscover = settings.adbPairingAutoDiscoverOnDialogOpen,
            onDiscover = { sessionPort.discoverPairingPort(settings.adbMdnsLanDiscoveryEnabled)?.let { it.host to it.port } },
            onDismissRequest = { showPairDialog = false },
            onConfirm = { host, port, code ->
                showPairDialog = false
                pair(host, port, code)
            },
        )
    }
}
