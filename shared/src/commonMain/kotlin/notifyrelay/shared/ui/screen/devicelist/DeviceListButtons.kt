package notifyrelay.shared.ui.screen.devicelist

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import github.xzynine.superislandui.support.AutoScrollText
import notifyrelay.base.util.image.BatteryIconConverter
import notifyrelay.domain.feature.device.model.DeviceInfo
import notifyrelay.shared.ui.common.DoubleClickConfirmButton
import notifyrelay.shared.ui.screen.DevicePanelEntryNameWidth
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.TextStyles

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
 * 设备列表内容区：横屏为可滚动左栏，竖屏为顶部横向列表。
 *
 * 仅负责布局编排与按钮调用，状态 derivation 与副作用保留在 `DeviceListScreen`。
 */
@Composable
fun DeviceListScreenContent(
    isLandscape: Boolean,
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
) {
    // 选中设备的 uuid；null 表示选中本机。按钮按 uuid 匹配，避免设备实例随电量更新换代导致匹配中断
    val selectedUuid = selectedDevice?.uuid
    // 组合期读取（不进 remember）：实现方读平台可观察状态时，充电变化可驱动重组
    val localChargingState = LocalDeviceListPort.current?.localChargingState() ?: '0'
    // 竖屏设备名的可用宽度上限。
    val portraitNameMaxWidth = DevicePanelEntryNameWidth
    if (isLandscape) {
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
                isLandscape = isLandscape,
                nameMaxWidth = null,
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
                        isLandscape = isLandscape,
                        nameMaxWidth = null,
                        selected = selectedUuid == device.uuid,
                        isOnline = deviceStates[device.uuid] == true,
                        onSelect = { onSelectDevice(device) },
                        onDelete = { onRequestDelete(device) },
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
                    isLandscape = isLandscape,
                    colorScheme = colorScheme,
                    textStyles = textStyles,
                )
            }

            RejectedDevicesButton(
                onShowRejectedDialog = onShowRejectedDialog,
                isLandscape = isLandscape,
                colorScheme = colorScheme,
                textStyles = textStyles,
            )
        }
    } else {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(colorScheme.background)
                    .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 12.dp),
        ) {
            DiscoverySwitch(
                discoveryEnabled = discoveryEnabled,
                onDiscoveryChange = onDiscoveryChange,
            )
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                item {
                    LocalDeviceEntry(
                        isLandscape = isLandscape,
                        nameMaxWidth = portraitNameMaxWidth,
                        selected = selectedUuid == null,
                        onSelect = { onSelectDevice(null) },
                        localBatteryLevel = localBatteryLevel,
                        localChargingState = localChargingState,
                        colorScheme = colorScheme,
                        textStyles = textStyles,
                    )
                }

                items(allDevices.filterNotNull().filter { authedDeviceUuids.contains(it.uuid) }) {
                    AuthenticatedDeviceEntry(
                        device = it,
                        isLandscape = isLandscape,
                        nameMaxWidth = portraitNameMaxWidth,
                        selected = selectedUuid == it.uuid,
                        isOnline = deviceStates[it.uuid] == true,
                        onSelect = { onSelectDevice(it) },
                        onDelete = { onRequestDelete(it) },
                        colorScheme = colorScheme,
                        textStyles = textStyles,
                    )
                }

                items(unauthedDevices) {
                    UnauthenticatedDeviceButton(
                        device = it,
                        deviceStates = deviceStates,
                        onSelectDevice = onSelectDevice,
                        isLandscape = isLandscape,
                        colorScheme = colorScheme,
                        textStyles = textStyles,
                    )
                }

                item {
                    RejectedDevicesButton(
                        onShowRejectedDialog = onShowRejectedDialog,
                        isLandscape = isLandscape,
                        colorScheme = colorScheme,
                        textStyles = textStyles,
                    )
                }
            }
        }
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
    isLandscape: Boolean,
    nameMaxWidth: Dp?,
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
        isLandscape = isLandscape,
        nameMaxWidth = nameMaxWidth,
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
    isLandscape: Boolean,
    nameMaxWidth: Dp?,
    selected: Boolean,
    isOnline: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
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
        isLandscape = isLandscape,
        nameMaxWidth = nameMaxWidth,
        onDelete = onDelete,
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
 * @param isLandscape 横屏占满整行，竖屏按内容宽度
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
    isLandscape: Boolean,
    nameMaxWidth: Dp? = null,
    onDelete: (() -> Unit)? = null,
    colorScheme: Colors,
    textStyles: TextStyles,
) {
    val port = LocalDeviceListPort.current
    // 设备换代时重置显示值，避免沿用上一台设备的电量
    val resetKey = device?.uuid
    val level = remember(resetKey) { mutableIntStateOf(knownLevel(batteryLevel)) }
    val charging = remember(resetKey) { mutableStateOf(chargingState) }

    LaunchedEffect(resetKey, batteryLevel) {
        val next = kotlin.math.abs(batteryLevel)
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
    val (batteryIcon, batteryColor) = BatteryIconConverter.glyphAndColor(level.intValue, isCharging)

    Row(
        verticalAlignment = Alignment.Top,
        modifier = if (isLandscape) Modifier.padding(bottom = 4.dp) else Modifier.padding(end = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            modifier = if (isLandscape) Modifier.weight(1f) else Modifier,
            horizontalAlignment = if (isLandscape) Alignment.Start else Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Box {
                Button(
                    onClick = onClick,
                    modifier =
                        Modifier
                            .defaultMinSize(minHeight = ButtonMinHeight)
                            .then(if (isLandscape) Modifier.fillMaxWidth() else Modifier.wrapContentWidth()),
                    insideMargin = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    colors =
                        if (selected) {
                            ButtonDefaults.buttonColorsPrimary()
                        } else {
                            ButtonDefaults.buttonColors()
                        },
                ) {
                    // 电量图标与设备名合成同一段富文本：图标是字体字符，与正文一起测量、一起滚动。
                    // 宽度上限由容器约束，测量给出不受约束影响的固有宽度。
                    val nameText = device?.displayName ?: LocalDeviceDisplayName
                    val nameColor = if (selected) colorScheme.onPrimary else colorScheme.primary
                    val iconFamily = port?.iconFontFamily()
                    val iconColor = port?.localBatteryColor(level.intValue, isCharging) ?: batteryColor
                    val content =
                        buildAnnotatedString {
                            if (isOnline) {
                                withStyle(
                                    SpanStyle(
                                        fontFamily = iconFamily,
                                        fontSize = 16.sp,
                                        color = iconColor,
                                    ),
                                ) {
                                    append(batteryIcon)
                                    append(" ")
                                }
                            }
                            append(nameText)
                        }
                    Box(modifier = Modifier.widthIn(max = nameMaxWidth ?: Dp.Unspecified)) {
                        AutoScrollText(
                            text = content,
                            style = textStyles.body2.copy(color = nameColor),
                            color = nameColor,
                        )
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
    isLandscape: Boolean,
    colorScheme: Colors,
    textStyles: TextStyles,
) {
    val isOnline = deviceStates[device.uuid] == true
    Box {
        Button(
            onClick = { onSelectDevice(device) },
            modifier = Modifier.deviceButtonLayout(isLandscape),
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

/**
 * 「查看已拒绝设备」按钮。
 */
@Composable
fun RejectedDevicesButton(
    onShowRejectedDialog: () -> Unit,
    isLandscape: Boolean,
    colorScheme: Colors,
    textStyles: TextStyles,
) {
    Button(
        onClick = onShowRejectedDialog,
        modifier = Modifier.deviceButtonLayout(isLandscape),
        insideMargin = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
        colors = ButtonDefaults.buttonColors(color = colorScheme.secondaryContainer),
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
    val level = kotlin.math.abs(batteryLevel)
    return if (level <= 100) level else 100
}

/**
 * 设备列表按钮的统一尺寸与间距：横屏占满整行，竖屏按内容宽度并留出右侧间隔。
 *
 * @param isLandscape 是否横屏。
 */
private fun Modifier.deviceButtonLayout(isLandscape: Boolean): Modifier =
    this
        .then(if (isLandscape) Modifier.fillMaxWidth() else Modifier)
        .defaultMinSize(minHeight = ButtonMinHeight)
        .then(if (isLandscape) Modifier.padding(vertical = 2.dp) else Modifier.padding(end = 6.dp))
