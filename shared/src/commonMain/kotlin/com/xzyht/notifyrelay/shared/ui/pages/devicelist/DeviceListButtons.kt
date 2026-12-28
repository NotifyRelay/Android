package com.xzyht.notifyrelay.shared.ui.pages.devicelist

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.media.MiPlayDeviceInfo
import com.xzyht.notifyrelay.domain.feature.media.MiPlayDeviceKind
import com.xzyht.notifyrelay.shared.ui.common.battery.BatteryIcon
import com.xzyht.notifyrelay.shared.ui.common.battery.BatteryIconConverter
import com.xzyht.notifyrelay.shared.ui.common.preference.DoubleClickConfirmButton
import com.xzyht.notifyrelay.superislandui.island.render.MarqueeText
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.StereoSpeaker
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.TextStyles
import kotlin.math.abs

/**
 * 当前是否处于导航转场。
 *
 * 由处于 NavDisplay 路由内容内的页面读取 [top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope] 后提供；
 * 默认 false，供不在 NavDisplay 路由内容内的调用方使用。转场进行中设备按钮的设备名不滚动。
 */
internal val LocalNavTransitionRunning = compositionLocalOf { false }

/**
 * 未选中任何设备时按钮显示的设备名。
 */
private val LocalDeviceDisplayName = "本机"

/**
 * 设备列表按钮的最小高度。
 */
private val ButtonMinHeight = 44.dp

/**
 * 离线灰点相对按钮右上角的内缩：按钮圆角 16dp、圆点 6dp，内缩 2dp 使圆点落在圆角弧上。
 */
private val OfflineBadgeInset = 2.dp

/**
 * 设备列表内容区：纵向可滚动的一栏，同时承载侧栏与弹出面板两种宿主。
 *
 * 仅负责布局编排与按钮调用，状态 derivation 与副作用保留在 `DeviceListScreen`。
 */
@Composable
fun DeviceListScreenContent(
    discoveryEnabled: Boolean,
    onDiscoveryChange: (Boolean) -> Unit,
    allDevices: List<DeviceInfo?>,
    authedDeviceUuids: Set<String>,
    deviceStates: Map<String, Boolean>,
    unauthedDevices: List<DeviceInfo>,
    selectedDevice: DeviceInfo?,
    onSelectDevice: (DeviceInfo?) -> Unit,
    onRequestDelete: (DeviceInfo) -> Unit,
    onShowRejectedDialog: () -> Unit,
    localBatteryLevel: Int,
    colorScheme: Colors,
    textStyles: TextStyles,
    audioDevices: List<MiPlayDeviceInfo> = emptyList(),
    audioKindByAuthedUuid: Map<String, MiPlayDeviceKind> = emptyMap(),
    selectedAudioDeviceId: String? = null,
    onSelectAudioDevice: (MiPlayDeviceInfo?) -> Unit = {},
) {
    // 选中设备的 uuid；null 表示选中本机。按钮按 uuid 匹配，避免设备实例随电量更新换代导致匹配中断
    val selectedUuid = selectedDevice?.uuid
    // 组合期读取（不进 remember）：实现方读平台可观察状态时，充电变化可驱动重组
    val localChargingState = LocalDeviceListPort.current?.localChargingState() ?: '0'
    Column(
        modifier =
            Modifier
                .fillMaxHeight()
                .fillMaxWidth()
                .background(colorScheme.background)
                .padding(12.dp)
                .verticalScroll(rememberScrollState()),
    ) {
        DiscoverySwitch(
            discoveryEnabled = discoveryEnabled,
            onDiscoveryChange = onDiscoveryChange,
        )
        LocalDeviceEntry(
            selected = selectedUuid == null,
            onSelect = { onSelectDevice(null) },
            localBatteryLevel = localBatteryLevel,
            localChargingState = localChargingState,
            colorScheme = colorScheme,
            textStyles = textStyles,
        )

        allDevices.forEach { device: DeviceInfo? ->
            if (device != null && authedDeviceUuids.contains(device.uuid)) {
                AuthenticatedDeviceEntry(
                    device = device,
                    selected = selectedUuid == device.uuid,
                    isOnline = deviceStates[device.uuid] == true,
                    onSelect = { onSelectDevice(device) },
                    onDelete = { onRequestDelete(device) },
                    audioKind = audioKindByAuthedUuid[device.uuid],
                    colorScheme = colorScheme,
                    textStyles = textStyles,
                )
            }
        }

        unauthedDevices.forEach {
            UnauthenticatedDeviceButton(
                device = it,
                deviceStates = deviceStates,
                onSelectDevice = onSelectDevice,
                fillRow = true,
                colorScheme = colorScheme,
                textStyles = textStyles,
            )
        }

        audioDevices.forEach { audio ->
            AudioDeviceEntry(
                device = audio,
                selected = audio.id == selectedAudioDeviceId,
                onClick = { onSelectAudioDevice(audio) },
                fillRow = true,
                colorScheme = colorScheme,
                textStyles = textStyles,
            )
        }

        RejectedDevicesButton(
            onShowRejectedDialog = onShowRejectedDialog,
            fillRow = true,
            colorScheme = colorScheme,
            textStyles = textStyles,
        )
    }
}

/**
 * 「显示未认证设备」开关。
 */
@Composable
fun DiscoverySwitch(
    discoveryEnabled: Boolean,
    onDiscoveryChange: (Boolean) -> Unit,
) {
    SwitchPreference(
        title = "显示未认证设备",
        checked = discoveryEnabled,
        onCheckedChange = onDiscoveryChange,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

/**
 * 本机按钮：设备为 null、恒在线、电量取平台侧本机电量。
 *
 * @param selected 是否为本机被选中
 * @param onSelect 点击本机按钮时的动作
 */
@Composable
private fun LocalDeviceEntry(
    selected: Boolean,
    onSelect: () -> Unit,
    localBatteryLevel: Int,
    localChargingState: Char,
    colorScheme: Colors,
    textStyles: TextStyles,
) {
    DeviceButton(
        device = null,
        selected = selected,
        onClick = onSelect,
        batteryLevel = localBatteryLevel,
        chargingState = localChargingState,
        isOnline = true,
        fillRow = true,
        colorScheme = colorScheme,
        textStyles = textStyles,
    )
}

/**
 * 已认证设备按钮：在线状态与电量取设备上报值，选中时显示删除按钮。
 *
 * @param selected 是否为当前选中项
 * @param isOnline 设备是否在线
 * @param onSelect 点击按钮时的动作
 * @param onDelete 确认后的删除动作
 */
@Composable
private fun AuthenticatedDeviceEntry(
    device: DeviceInfo,
    selected: Boolean,
    isOnline: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
    audioKind: MiPlayDeviceKind?,
    colorScheme: Colors,
    textStyles: TextStyles,
) {
    DeviceButton(
        device = device,
        selected = selected,
        onClick = onSelect,
        batteryLevel = device.batteryLevel,
        chargingState = device.chargingStatus,
        isOnline = isOnline,
        fillRow = true,
        onDelete = onDelete,
        audioKind = audioKind,
        colorScheme = colorScheme,
        textStyles = textStyles,
    )
}

/**
 * 设备按钮：本机与已认证设备共用同一套尺寸、选中态、电量图标与离线灰点。
 *
 * 电量与充电状态取设备上报的原始值；未知电量（绝对值大于 100）与未知充电状态（'*'）保持已显示的值。
 *
 * @param device 设备信息；null 表示本机
 * @param selected 是否为当前选中项，决定按钮配色与删除按钮
 * @param onClick 点击按钮时的动作
 * @param batteryLevel 设备上报的电量，绝对值为 0-100 时生效
 * @param chargingState 充电状态字符：'1' 充电 / '0' 未充电 / '*' 未知
 * @param isOnline 设备是否在线；离线时按钮右上角显示灰点并省略电量图标
 * @param fillRow 占满整行；false 时按内容宽度
 * @param nameMaxWidth 设备名的可用宽度上限；null 表示不额外限宽
 * @param onDelete 选中时显示的删除动作；null 时按钮只有选中态
 */
@Composable
fun DeviceButton(
    device: DeviceInfo?,
    selected: Boolean,
    onClick: () -> Unit,
    batteryLevel: Int,
    chargingState: Char,
    isOnline: Boolean,
    fillRow: Boolean,
    nameMaxWidth: Dp? = null,
    onDelete: (() -> Unit)? = null,
    audioKind: MiPlayDeviceKind? = null,
    colorScheme: Colors,
    textStyles: TextStyles,
) {
    val port = LocalDeviceListPort.current
    // 设备换代时重置显示值，避免沿用上一台设备的电量
    val resetKey = device?.uuid
    val level = remember(resetKey) { mutableIntStateOf(knownLevel(batteryLevel)) }
    val charging = remember(resetKey) { mutableStateOf(chargingState) }

    LaunchedEffect(resetKey, batteryLevel) {
        val next = abs(batteryLevel)
        if (next <= 100 && next != level.intValue) {
            level.intValue = next
        }
    }

    LaunchedEffect(resetKey, chargingState) {
        if (chargingState != '*' && chargingState != charging.value) {
            charging.value = chargingState
        }
    }

    val isCharging = BatteryIconConverter.isCharging(charging.value)
    val (batteryIcon, batteryColor) = BatteryIconConverter.symbolAndColor(level.intValue, isCharging)

    Row(
        verticalAlignment = Alignment.Top,
        modifier = if (fillRow) Modifier.padding(bottom = 4.dp) else Modifier.padding(end = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            modifier = if (fillRow) Modifier.weight(1f) else Modifier,
            horizontalAlignment = if (fillRow) Alignment.Start else Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Box {
                Button(
                    onClick = onClick,
                    modifier =
                        Modifier
                            .defaultMinSize(minHeight = ButtonMinHeight)
                            .then(if (fillRow) Modifier.fillMaxWidth() else Modifier.wrapContentWidth()),
                    insideMargin = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    colors =
                        if (selected) {
                            ButtonDefaults.buttonColorsPrimary()
                        } else {
                            ButtonDefaults.buttonColors()
                        },
                ) {
                    // 已认证音频设备以扬声器为主体、电池缩为右上角角标；其他设备电池在前，设备名超出上限时滚动。
                    val nameText = device?.displayName ?: LocalDeviceDisplayName
                    val nameColor = if (selected) colorScheme.onPrimary else colorScheme.primary
                    val iconColor = port?.localBatteryColor(level.intValue, isCharging) ?: batteryColor
                    Box(modifier = Modifier.widthIn(max = nameMaxWidth ?: Dp.Unspecified)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (audioKind != null) {
                                Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                                    Symbol(
                                        symbol = MiuixIcons.Symbol.StereoSpeaker,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                        tint = nameColor,
                                    )
                                    if (isOnline) {
                                        Box(modifier = Modifier.align(Alignment.TopEnd)) {
                                            BatteryIcon(
                                                symbol = batteryIcon,
                                                color = iconColor,
                                                size = 12.dp,
                                            )
                                        }
                                    }
                                }
                            } else if (isOnline) {
                                BatteryIcon(
                                    symbol = batteryIcon,
                                    color = iconColor,
                                    size = 24.dp,
                                )
                            }
                            MarqueeText(
                                text = nameText,
                                style = textStyles.body2.copy(color = nameColor),
                                color = nameColor,
                                enabled = !LocalNavTransitionRunning.current,
                            )
                        }
                    }
                }
                if (!isOnline) {
                    OfflineBadge(modifier = Modifier.align(Alignment.TopEnd), colorScheme = colorScheme)
                }
            }
        }

        if (selected && device != null && onDelete != null) {
            Spacer(Modifier.width(4.dp))
            DeleteDeviceButton(onDelete = onDelete, colorScheme = colorScheme)
        }
    }
}

/**
 * 选中设备旁的删除按钮：首次点击进入确认文案，二次点击执行删除。
 *
 * @param onDelete 确认后的删除动作
 * @param colorScheme 按钮配色来源
 */
@Composable
private fun DeleteDeviceButton(
    onDelete: () -> Unit,
    colorScheme: Colors,
) {
    DoubleClickConfirmButton(
        text = "删除",
        confirmText = "确认?",
        onClick = {},
        onConfirm = onDelete,
        modifier =
            Modifier
                .defaultMinSize(minHeight = ButtonMinHeight, minWidth = 60.dp)
                .heightIn(min = ButtonMinHeight)
                .widthIn(min = 60.dp),
        colors = ButtonDefaults.buttonColors(color = colorScheme.error),
        confirmColors = ButtonDefaults.buttonColors(color = colorScheme.error),
        textColor = colorScheme.onError,
        confirmTextColor = colorScheme.onError,
    )
}

/**
 * 未认证设备按钮。
 */
@Composable
fun UnauthenticatedDeviceButton(
    device: DeviceInfo,
    deviceStates: Map<String, Boolean>,
    onSelectDevice: (DeviceInfo?) -> Unit,
    fillRow: Boolean,
    colorScheme: Colors,
    textStyles: TextStyles,
) {
    val isOnline = deviceStates[device.uuid] == true
    Box {
        Button(
            onClick = { onSelectDevice(device) },
            modifier = Modifier.deviceButtonLayout(fillRow),
            insideMargin = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
            colors = ButtonDefaults.buttonColors(color = colorScheme.surface),
        ) {
            Text(
                device.displayName,
                style = textStyles.body2.copy(color = colorScheme.primary),
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!isOnline) {
            OfflineBadge(modifier = Modifier.align(Alignment.TopEnd), colorScheme = colorScheme)
        }
    }
}

/** 发现的兼容音频设备条目：显示宣告类型图标与设备名，不显示电量；点击只选中。 */
@Composable
private fun AudioDeviceEntry(
    device: MiPlayDeviceInfo,
    selected: Boolean,
    onClick: () -> Unit,
    fillRow: Boolean,
    colorScheme: Colors,
    textStyles: TextStyles,
) {
    Row(
        verticalAlignment = Alignment.Top,
        modifier = if (fillRow) Modifier.padding(bottom = 4.dp) else Modifier.padding(end = 6.dp),
    ) {
        Button(
            onClick = onClick,
            modifier =
                Modifier
                    .then(if (fillRow) Modifier.fillMaxWidth() else Modifier.wrapContentWidth())
                    .defaultMinSize(minHeight = ButtonMinHeight),
            insideMargin = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            colors =
                if (selected) {
                    ButtonDefaults.buttonColorsPrimary()
                } else {
                    ButtonDefaults.buttonColors()
                },
        ) {
            val nameColor = if (selected) colorScheme.onPrimary else colorScheme.primary
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Symbol(
                    symbol = audioDeviceSymbol(device.kind),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = nameColor,
                )
                Text(
                    device.name,
                    style = textStyles.body2.copy(color = nameColor),
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * 「查看已拒绝设备」按钮。
 */
@Composable
fun RejectedDevicesButton(
    onShowRejectedDialog: () -> Unit,
    fillRow: Boolean,
    colorScheme: Colors,
    textStyles: TextStyles,
) {
    Button(
        onClick = onShowRejectedDialog,
        modifier = Modifier.deviceButtonLayout(fillRow),
        insideMargin = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
        colors = ButtonDefaults.buttonColors(color = colorScheme.surface),
    ) {
        Text(
            "查看已拒绝设备",
            style = textStyles.body2.copy(color = colorScheme.secondary),
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 按钮右上角的离线灰点。
 *
 * @param modifier 对齐修饰符，由调用方给出
 * @param colorScheme 灰点配色来源
 */
@Composable
private fun OfflineBadge(
    modifier: Modifier,
    colorScheme: Colors,
) {
    Badge(
        modifier = modifier.offset(x = -OfflineBadgeInset, y = OfflineBadgeInset),
        containerColor = colorScheme.disabledOnSurface,
    )
}

/**
 * 电量初值：取上报值的绝对值，落在 0-100 时直接使用，超出时按满电显示。
 */
private fun knownLevel(batteryLevel: Int): Int {
    val level = abs(batteryLevel)
    return if (level <= 100) level else 100
}

/**
 * 设备列表按钮的统一尺寸与间距：横屏占满整行，竖屏按内容宽度并留出右侧间隔。
 *
 * @param fillRow 是否占满整行。
 */
private fun Modifier.deviceButtonLayout(fillRow: Boolean): Modifier =
    this
        .then(if (fillRow) Modifier.fillMaxWidth() else Modifier)
        .defaultMinSize(minHeight = ButtonMinHeight)
        .then(if (fillRow) Modifier.padding(vertical = 2.dp) else Modifier.padding(end = 6.dp))
