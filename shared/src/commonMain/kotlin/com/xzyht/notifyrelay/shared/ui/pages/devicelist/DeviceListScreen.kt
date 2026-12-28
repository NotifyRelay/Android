package com.xzyht.notifyrelay.shared.ui.pages.devicelist

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.media.EMPTY_MIPLAY_STATE
import com.xzyht.notifyrelay.domain.feature.media.MiPlayAudioPortRegistry
import com.xzyht.notifyrelay.domain.feature.media.MiPlayDeviceInfo
import com.xzyht.notifyrelay.shared.feature.device.viewmodel.LocalDevicePortsProvider
import com.xzyht.notifyrelay.shared.ui.common.battery.BatteryIconConverter
import com.xzyht.notifyrelay.shared.ui.dialog.PairingMode
import com.xzyht.notifyrelay.shared.ui.navigation.Navigator
import com.xzyht.notifyrelay.shared.ui.pages.history.HistoryScreen
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 设备列表内容的渲染参数。 */
data class DeviceListContentArgs(
    val discoveryEnabled: Boolean,
    val onDiscoveryChange: (Boolean) -> Unit,
    val allDevices: List<DeviceInfo?>,
    val authedDeviceUuids: Set<String>,
    val deviceStates: Map<String, Boolean>,
    val unauthedDevices: List<DeviceInfo>,
    val selectedDevice: DeviceInfo?,
    val onSelectDevice: (DeviceInfo?) -> Unit,
    val onRequestDelete: (DeviceInfo) -> Unit,
    val onShowRejectedDialog: () -> Unit,
    val localBatteryLevel: Int,
    /** 发现的音频设备（含已认证与未认证）；仅在主设备列表注入。 */
    val audioDevices: List<MiPlayDeviceInfo> = emptyList(),
    /** 已认证设备 uuid → 音频主体图标，用于给已认证音频设备换用主体图标。 */
    val audioSymbolByAuthedUuid: Map<String, VariableSymbol> = emptyMap(),
    /** NotifyRelay 设备 IP → 声明的设备类型，用于音频设备按 NR 类型取图标。 */
    val nrDeviceTypesByIp: Map<String, String> = emptyMap(),
    /** 当前选中的音频设备 id；null 表示未选中音频设备。 */
    val selectedAudioDeviceId: String? = null,
    /** 选中某个音频设备；只更新选中态，不发起投送。 */
    val onSelectAudioDevice: (MiPlayDeviceInfo?) -> Unit = {},
)

/**
 * 设备列表屏幕
 * 纯 Compose 实现，弹窗返回逻辑由父组件统一处理
 * 支持横屏（左侧列表）和竖屏（顶部列表）两种布局
 */
@Composable
fun DeviceListScreen(
    state: DeviceListScreenState = rememberDeviceListScreenState(),
    content: @Composable (DeviceListContentArgs) -> Unit,
) {
    val deviceListPort = LocalDeviceListPort.current
    val specialMode = LocalAudioDeviceListSpecialMode.current.value
    val provider = LocalDevicePortsProvider.current ?: error("LocalDevicePortsProvider 未提供")
    val deviceManager = remember(provider) { provider.admin() }
    val miplayPort = MiPlayAudioPortRegistry.current
    val miplayUpdates = miplayPort?.updates
    val miplayState: com.xzyht.notifyrelay.domain.feature.media.MiPlayState by
        (
            if (miplayUpdates != null) {
                miplayUpdates.collectAsState()
            } else {
                remember { mutableStateOf(EMPTY_MIPLAY_STATE) }
            }
        )
    var authedDeviceUuids by rememberSaveable { mutableStateOf(setOf<String>()) }
    var rejectedDeviceUuids by rememberSaveable { mutableStateOf(setOf<String>()) }
    var discoveryEnabled by rememberSaveable { mutableStateOf(true) }
    val deviceMap: Map<String, Pair<DeviceInfo, Boolean>> by deviceManager.devices.collectAsState(initial = emptyMap())
    val devices: List<DeviceInfo> = deviceMap.values.map { it.first }
    val deviceStates: Map<String, Boolean> = deviceMap.mapValues { it.value.second }
    var selectedDevice by remember { mutableStateOf(GlobalSelectedDeviceHolder.selectedDevice) }
    var selectedAudioDeviceId by remember { mutableStateOf(SelectedAudioDeviceHolder.selected?.id) }
    // 组合期读取（不进 remember）：实现方读平台可观察状态时，电量变化可驱动本页重组
    val localBatteryLevel = deviceListPort?.localBatteryLevel() ?: 0
    val allDevices: List<DeviceInfo?> = listOf<DeviceInfo?>(null) + devices
    val validAuthedDeviceUuids = authedDeviceUuids.intersect(devices.map { it.uuid }.toSet())
    val unauthedDevices =
        if (discoveryEnabled) {
            devices.filter { d ->
                !validAuthedDeviceUuids.contains(d.uuid) && !rejectedDeviceUuids.contains(d.uuid)
            }
        } else {
            emptyList()
        }
    val rejectedDevices =
        rejectedDeviceUuids.map { uuid ->
            devices.find { it.uuid == uuid } ?: DeviceInfo(uuid, "未知设备", "", 0)
        }
    // 已认证设备按 IP 匹配音频设备类型；未被认证设备按 IP 去重，优先显示为音频设备
    val authedIps = validAuthedDeviceUuids.mapNotNull { uuid -> devices.find { it.uuid == uuid }?.ip }.toSet()
    // 特例仅限音乐控制页的设备列表；其余页面保持原始设备列表，不注入音频设备与图标替换
    val audioKindByAuthedUuid =
        if (specialMode) {
            validAuthedDeviceUuids
                .mapNotNull { uuid ->
                    val ip = devices.find { it.uuid == uuid }?.ip ?: return@mapNotNull null
                    val matched = miplayState.devices.firstOrNull { it.ip == ip } ?: return@mapNotNull null
                    uuid to matched.kind
                }.toMap()
        } else {
            emptyMap()
        }
    val nrDeviceTypesByIp =
        if (specialMode) {
            val authMap = deviceManager.getAuthenticatedDevices()
            devices
                .filter { it.ip.isNotBlank() }
                .mapNotNull { device ->
                    val type =
                        device.deviceType?.takeIf { it.isNotBlank() && it != "unknown" }
                            ?: authMap[device.uuid]?.deviceType?.takeIf { it.isNotBlank() && it != "unknown" }
                    if (type != null) device.ip to type else device.ip to ""
                }.toMap()
        } else {
            emptyMap()
        }
    val audioSymbolByAuthedUuid =
        if (specialMode) {
            audioKindByAuthedUuid.mapValues { (uuid, kind) ->
                val ip = devices.find { it.uuid == uuid }?.ip
                val nrType = ip?.let { nrDeviceTypesByIp[it] }
                if (nrType != null) nrAudioDeviceSymbol(nrType) else audioDeviceSymbol(kind)
            }
        } else {
            emptyMap()
        }
    val audioDevices =
        if (specialMode) {
            miplayState.devices.filter { device ->
                device.ip !in authedIps &&
                    unauthedDevices.none { it.ip == device.ip }
            }
        } else {
            emptyList()
        }
    val unauthedWithoutAudio =
        if (specialMode) {
            unauthedDevices.filter { device ->
                miplayState.devices.none { it.ip == device.ip }
            }
        } else {
            unauthedDevices
        }
    // 离开特例模式时清除音频选中态；选中的音频设备若已不在发现结果中则清空
    LaunchedEffect(miplayState.devices, specialMode) {
        val current = selectedAudioDeviceId
        if (!specialMode || (current != null && miplayState.devices.none { it.id == current })) {
            selectedAudioDeviceId = null
            SelectedAudioDeviceHolder.selected = null
        }
    }
    val onSelectAudioDevice: (MiPlayDeviceInfo?) -> Unit = { audio ->
        if (audio == null) {
            selectedAudioDeviceId = null
            SelectedAudioDeviceHolder.selected = null
        } else {
            selectedAudioDeviceId = audio.id
            SelectedAudioDeviceHolder.selected = audio
            selectedDevice = null
            GlobalSelectedDeviceHolder.selectedDevice = null
        }
    }

    fun findOtherUuidsWithSameIp(
        ip: String,
        exceptUuid: String,
    ): List<String> =
        deviceMap.values
            .map { it.first }
            .filter { it.ip == ip && it.uuid != exceptUuid && authedDeviceUuids.contains(it.uuid) }
            .map { it.uuid }
    // 配对码弹窗关闭代表一次配对流程结束，此时强制重取认证表：deviceMap 的刷新是异步的，
    // 只靠它可能晚一拍，列表会短暂把刚配对的设备仍算作未认证。
    LaunchedEffect(deviceMap, state.showRejectedDialog, state.showPairingCodeDialog) {
        val authMap = deviceManager.getAuthenticatedDevices()
        authedDeviceUuids = authMap.filter { (_, auth) -> auth.isAccepted }.keys.toSet()
        rejectedDeviceUuids = deviceManager.getRejectedDevices()
    }
    val onSelectDevice: (DeviceInfo?) -> Unit = { deviceInfo ->
        if (deviceInfo == null) {
            selectedDevice = null
            selectedAudioDeviceId = null
            SelectedAudioDeviceHolder.selected = null
            GlobalSelectedDeviceHolder.selectedDevice = null
        } else if (authedDeviceUuids.contains(deviceInfo.uuid)) {
            selectedDevice = deviceInfo
            selectedAudioDeviceId = null
            SelectedAudioDeviceHolder.selected = null
            GlobalSelectedDeviceHolder.selectedDevice = deviceInfo
        } else {
            state.pendingConnectDevice = deviceInfo
            state.pairingCodeDialogMode = PairingMode.CLIENT_MODE
            state.showPairingCodeDialog = true
        }
    }
    val onRequestDelete: (DeviceInfo) -> Unit = { device ->
        state.pendingDeleteDevice = device
        state.showDeleteConfirm = true
    }
    content(
        DeviceListContentArgs(
            discoveryEnabled = discoveryEnabled,
            onDiscoveryChange = { discoveryEnabled = it },
            allDevices = allDevices,
            authedDeviceUuids = authedDeviceUuids,
            deviceStates = deviceStates,
            unauthedDevices = unauthedWithoutAudio,
            selectedDevice = selectedDevice,
            onSelectDevice = onSelectDevice,
            onRequestDelete = onRequestDelete,
            onShowRejectedDialog = { state.showRejectedDialog = true },
            localBatteryLevel = localBatteryLevel,
            audioDevices = audioDevices,
            audioSymbolByAuthedUuid = audioSymbolByAuthedUuid,
            nrDeviceTypesByIp = nrDeviceTypesByIp,
            selectedAudioDeviceId = selectedAudioDeviceId,
            onSelectAudioDevice = onSelectAudioDevice,
        ),
    )
    // 配对码弹窗由宿主在页面 Scaffold 层渲染：弹窗依赖 Scaffold 的 popup host，
    // 挂在本页内会让竖屏下（本页位于 SidePanel 的 popup 内）弹窗被面板边界裁掉。
    RejectedDeviceRestoreDialog(
        state = state,
        deviceManager = deviceManager,
        rejectedDevices = rejectedDevices,
        findOtherUuidsWithSameIp = ::findOtherUuidsWithSameIp,
        onRejectedUuidsChange = { rejectedDeviceUuids = it },
    )
    // 删除确认弹窗由宿主在页面 Scaffold 层渲染：弹窗与配对码弹窗同属根 dialog 层，
    // 挂在本页内会随竖屏设备面板收起一起离开组合。这里只登记待删设备与两个收尾动作。
    state.removeAuthedUuid = { uuid -> authedDeviceUuids = authedDeviceUuids - uuid }
    state.closeDeleteConfirm = {
        selectedDevice = null
        selectedAudioDeviceId = null
        SelectedAudioDeviceHolder.selected = null
        GlobalSelectedDeviceHolder.selectedDevice = null
        state.showDeleteConfirm = false
        state.pendingDeleteDevice = null
    }
}

/**
 * 设备列表页签内容。
 *
 * 两端的渲染参数与来源完全一致，差异只在于宿主何时取到 [DeviceListContentArgs]；
 * 取值仍由各自的导航图负责，这里只负责把参数展开成页面。
 *
 * @param args 设备列表的渲染参数。
 * @param onSelectDevice 选中设备的回调；桌面端在此额外同步全局选中态并切页。
 */
@Composable
fun DeviceListTabContent(
    args: DeviceListContentArgs,
    onSelectDevice: (DeviceInfo?) -> Unit = args.onSelectDevice,
) {
    DeviceListScreenContent(
        discoveryEnabled = args.discoveryEnabled,
        onDiscoveryChange = args.onDiscoveryChange,
        allDevices = args.allDevices,
        authedDeviceUuids = args.authedDeviceUuids,
        deviceStates = args.deviceStates,
        unauthedDevices = args.unauthedDevices,
        selectedDevice = args.selectedDevice,
        onSelectDevice = onSelectDevice,
        onRequestDelete = args.onRequestDelete,
        onShowRejectedDialog = args.onShowRejectedDialog,
        localBatteryLevel = args.localBatteryLevel,
        audioDevices = args.audioDevices,
        audioSymbolByAuthedUuid = args.audioSymbolByAuthedUuid,
        nrDeviceTypesByIp = args.nrDeviceTypesByIp,
        selectedAudioDeviceId = args.selectedAudioDeviceId,
        onSelectAudioDevice = args.onSelectAudioDevice,
        colorScheme = MiuixTheme.colorScheme,
        textStyles = MiuixTheme.textStyles,
    )
}

/**
 * 历史页签内容：通知、超级岛、文件传输三个子页，聊天测试开启时追加第四个。
 *
 * 前三个子页两端同源；聊天测试依赖平台的消息发送能力，由调用方注入。
 * 外部切页请求经 [com.xzyht.notifyrelay.shared.ui.navigation.LocalHistoryTabRequest] 由宿主提供。
 *
 * @param navigator 当前导航器。
 * @param chatTest 聊天测试子页。
 */
@Composable
fun HistoryTabContent(
    navigator: Navigator,
    chatTest: @Composable () -> Unit,
) {
    HistoryScreen(navigator, chatTest = chatTest)
}

/**
 * 设备列表屏幕状态管理类
 * 用于在父组件和子组件之间共享弹窗状态
 */
@Stable
class DeviceListScreenState {
    var pendingConnectDevice by mutableStateOf<DeviceInfo?>(null)
    var showRejectedDialog by mutableStateOf(false)
    var showPairingCodeDialog by mutableStateOf(false)
    var pairingCodeDialogMode by mutableStateOf(PairingMode.SERVER_MODE)
    var showDeleteConfirm by mutableStateOf(false)

    /** 等待确认删除的设备；null 表示没有待删项。 */
    var pendingDeleteDevice by mutableStateOf<DeviceInfo?>(null)

    /** 删除成功后从已认证集合移除该 uuid 的回调，由设备列表在组合期写入。 */
    var removeAuthedUuid: (String) -> Unit = {}

    /** 删除弹窗关闭时的收尾，由设备列表在组合期写入。 */
    var closeDeleteConfirm: () -> Unit = {}

    /**
     * 检查是否有任何弹窗显示
     */
    fun hasAnyDialogShowing(): Boolean = showRejectedDialog || showPairingCodeDialog || showDeleteConfirm

    /**
     * 关闭所有弹窗
     */
    fun dismissAllDialogs() {
        showRejectedDialog = false
        showPairingCodeDialog = false
        showDeleteConfirm = false
        pendingConnectDevice = null
        pendingDeleteDevice = null
    }
}

/** 设备展示信息与可保存表示的互转：重建后恢复待配对/待删除的设备。 */
private fun DeviceInfo.toSaveableParts(): ArrayList<String> = arrayListOf(uuid, displayName, ip, port.toString(), batteryLevel.toString(), chargingStatus.toString())

private fun deviceInfoFromSaveableParts(parts: List<String>): DeviceInfo =
    DeviceInfo(
        uuid = parts[0],
        displayName = parts[1],
        ip = parts[2],
        port = parts[3].toIntOrNull() ?: 0,
        batteryLevel = parts[4].toIntOrNull() ?: -1,
        chargingStatus = parts.getOrNull(5)?.firstOrNull() ?: '*',
    )

/** 把弹窗开关与待处理设备写入保存态：旋转后配对弹窗与删除确认不丢失。 */
private val DeviceListScreenStateSaver: Saver<DeviceListScreenState, Any> =
    listSaver(
        save = { state ->
            listOf(
                state.pendingConnectDevice?.toSaveableParts() ?: arrayListOf<String>(),
                state.showRejectedDialog,
                state.showPairingCodeDialog,
                state.pairingCodeDialogMode.name,
                state.showDeleteConfirm,
                state.pendingDeleteDevice?.toSaveableParts() ?: arrayListOf<String>(),
            )
        },
        restore = { values ->
            @Suppress("UNCHECKED_CAST")
            fun deviceAt(index: Int): DeviceInfo? = (values[index] as List<String>).takeIf { it.isNotEmpty() }?.let(::deviceInfoFromSaveableParts)
            DeviceListScreenState().apply {
                pendingConnectDevice = deviceAt(0)
                showRejectedDialog = values[1] as Boolean
                showPairingCodeDialog = values[2] as Boolean
                pairingCodeDialogMode = runCatching { PairingMode.valueOf(values[3] as String) }.getOrDefault(PairingMode.SERVER_MODE)
                showDeleteConfirm = values[4] as Boolean
                pendingDeleteDevice = deviceAt(5)
            }
        },
    )

/** 创建并记住 [DeviceListScreenState]；弹窗开关与待处理设备跨旋转保留。 */
@Composable
fun rememberDeviceListScreenState(): DeviceListScreenState = rememberSaveable(saver = DeviceListScreenStateSaver) { DeviceListScreenState() }

/**
 * 设备列表页所需的本机信息。
 *
 * 电量与充电状态属平台能力，由宿主实现后注入；电池图标与颜色由 `:shared` 的电池组件渲染，
 * 页面本身只做展示。
 */
interface DeviceListPort {
    /**
     * 本机电量（0-100）。
     *
     * 在组合期内调用：实现方读取平台侧的可观察状态即可让页面随电量变化重组。
     */
    fun localBatteryLevel(): Int

    /** 充电状态字符：'1' 充电 / '0' 未充电；与 [localBatteryLevel] 同为组合期内调用。 */
    fun localChargingState(): Char

    /** 本机电池图标颜色：充电中恒为绿色，其余按电量分档；两平台同源，默认实现即可。 */
    fun localBatteryColor(
        level: Int,
        charging: Boolean,
    ): Color = BatteryIconConverter.color(level, charging)
}

/** 由宿主提供实现。 */
val LocalDeviceListPort = staticCompositionLocalOf<DeviceListPort?> { null }

/** 主设备列表是否处于音乐控制页的音频设备特例模式；其余页面保持原始设备列表。 */
val LocalAudioDeviceListSpecialMode = compositionLocalOf<MutableState<Boolean>> { mutableStateOf(false) }
