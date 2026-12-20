package com.xzyht.notifyrelay.shared.ui.pages.scrcpy

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xzyht.notifyrelay.domain.feature.device.model.SelectedDeviceInfo
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpyDefaults
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpySettings
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.LocalScrcpySessionPort
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.LocalScrcpySettingsPort
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.ScrcpyConnectedTarget
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.ScrcpyEndpoint
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.ScrcpySessionPort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalToastPort
import com.xzyht.notifyrelay.shared.ui.common.layout.AppPageLazyColumn
import com.xzyht.notifyrelay.shared.ui.common.layout.SectionSmallTitle
import com.xzyht.notifyrelay.shared.ui.common.theme.UiSpacing
import com.xzyht.notifyrelay.shared.ui.navigation.LocalNavigator
import com.xzyht.notifyrelay.shared.ui.navigation.Route
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.GlobalSelectedDeviceHolder
import com.xzyht.notifyrelay.shared.ui.pages.settings.ScrcpySessionHolder
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.time.Duration.Companion.milliseconds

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

    // 连接态、连接中与忙碌都是瞬时态，由端口实测或本次组合的协程驱动；旋转后不保存，
    // 否则旧协程已被取消而标志仍为真，按钮会一直禁用
    var adbConnected by remember { mutableStateOf(false) }
    var adbConnecting by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var statusLine by rememberSaveable { mutableStateOf("") }
    var connectedDeviceLabel by rememberSaveable { mutableStateOf("") }
    var audioSupported by rememberSaveable { mutableStateOf(true) }
    // 投屏会话是否运行：重建后以端口持有的真实运行态为准，不把进行中的会话显示成已停止
    var sessionStarted by remember { mutableStateOf(sessionPort.isSessionRunning()) }
    var showPairDialog by rememberSaveable { mutableStateOf(false) }
    var eventLog by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var connectedTargets by remember { mutableStateOf<List<ScrcpyConnectedTarget>>(emptyList()) }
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

    LaunchedEffect(sessionPort, endpoint) {
        connectedTargets = sessionPort.connectedTargets()
        adbConnected = sessionPort.isAdbConnected()
        // 恢复时只把「正在运行」的会话置为运行态；已停止的会话不因页面重建被当作已启动
        sessionStarted = sessionPort.isSessionRunning()
        ScrcpySessionHolder.running = sessionStarted
        if (adbConnected) {
            endpoint?.let { statusLine = it.host + ":" + it.port }
            connectedDeviceLabel = sessionPort.deviceCapabilities()?.model ?: endpoint?.host.orEmpty()
        }
    }

    // 连接巡检：断开后停止投屏并复位状态
    LaunchedEffect(adbConnected, endpoint) {
        if (!adbConnected) return@LaunchedEffect
        val current = endpoint ?: return@LaunchedEffect
        while (adbConnected) {
            delay(KEEPALIVE_INTERVAL_MS.milliseconds)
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
                delay(AUTO_RECONNECT_INTERVAL_MS.milliseconds)
                continue
            }
            val connected = sessionPort.connect(discovered)
            adbConnected = connected
            if (connected) {
                statusLine = discovered.host + ":" + discovered.port
                log("ADB 自动重连成功：" + discovered.host + ":" + discovered.port)
            } else {
                delay(AUTO_RECONNECT_INTERVAL_MS.milliseconds)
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
            statusLine = ""
            connectedDeviceLabel = ""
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
    // 本机与 PC 没有可作为投屏目标的显示端，只展示已连接的 adb 设备
    val readonlyTargetsOnly = currentDevice == null || deviceType == "pc"

    // overlay 系弹窗（配对、滑杆输入）依赖 Scaffold 提供的 popup host：本页此前没有
    // Scaffold，玻璃形态下弹窗内容无处承载。
    Scaffold(containerColor = MiuixTheme.colorScheme.background) { paddingValues ->
        AppPageLazyColumn(
            contentPadding = PaddingValues(0.dp),
            scrollBehavior = null,
            modifier = Modifier.fillMaxSize().padding(paddingValues),
        ) {
            if (readonlyTargetsOnly) {
                item { SectionSmallTitle("已连接的 ADB 设备") }
                if (connectedTargets.isEmpty()) {
                    item {
                        Text(
                            text = "当前没有已连接的 ADB 设备",
                            modifier = Modifier.padding(horizontal = UiSpacing.PageHorizontal),
                        )
                    }
                } else {
                    connectedTargets.forEach { target ->
                        item {
                            Card {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(UiSpacing.CardContent),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Spacer(
                                        Modifier
                                            .size(8.dp)
                                            .background(MiuixTheme.colorScheme.primary, CircleShape),
                                    )
                                    Spacer(Modifier.width(UiSpacing.CardContent))
                                    Column {
                                        Text(target.label, fontWeight = FontWeight.Medium)
                                        Text(
                                            target.endpoint.host + ":" + target.endpoint.port,
                                            fontSize = 13.sp,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(UiSpacing.BottomContent)) }
                return@AppPageLazyColumn
            }

            item {
                ScrcpyStatusCard(
                    statusLine = statusLine,
                    adbConnected = adbConnected,
                    snapshot = snapshot,
                    connectedDeviceLabel = connectedDeviceLabel,
                    selectedDevice = currentDevice,
                )
            }

            // 走到这里已排除本机与 PC（见上方 readonlyTargetsOnly 的提前返回），currentDevice 必然非空
            // 「断开」只对当前已连上的那台设备显示，其余设备给「连接」
            val isConnectedTarget = adbConnected && statusLine == currentDevice.ip + ":" + endpoint?.port
            item {
                ScrcpyDeviceTile(
                    device = currentDevice,
                    connected = isConnectedTarget,
                    actionText = if (isConnectedTarget) "断开" else "连接",
                    actionEnabled = !busy && !adbConnecting,
                    actionInProgress = adbConnecting,
                    onContentClick = { toast.short("点击连接按钮可连接设备") },
                    onAction = {
                        if (isConnectedTarget) {
                            disconnect()
                        } else {
                            endpoint?.let { connect(it) }
                        }
                    },
                    onLongClick = {
                        val current = endpoint
                        if (current != null) {
                            val ok =
                                sessionPort.createPinnedShortcut(current, currentDevice.displayName)
                            log(if (ok) "已创建桌面快捷方式" else "创建快捷方式失败")
                            toast.short(if (ok) "已创建快捷方式" else "创建快捷方式失败")
                        }
                    },
                )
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
                                sessionPort.openFullscreen(current, currentDevice.displayName, settings)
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
                onDiscover = {
                    sessionPort
                        .discoverPairingPort(settings.adbMdnsLanDiscoveryEnabled)
                        ?.let { it.host to it.port }
                },
                onDismissRequest = { showPairDialog = false },
                onConfirm = { host, port, code ->
                    showPairDialog = false
                    pair(host, port, code)
                },
            )
        }
    }
}
