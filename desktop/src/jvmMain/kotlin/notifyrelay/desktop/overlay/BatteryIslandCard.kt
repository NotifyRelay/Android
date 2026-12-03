package notifyrelay.desktop.overlay

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import github.xzynine.superislandui.common.AutoScrollText
import github.xzynine.superislandui.floating.common.IslandMetrics
import github.xzynine.superislandui.floating.common.SUPER_ISLAND_CARD_CORNER_RADIUS
import github.xzynine.superislandui.floating.common.SuperIslandExpandableCard
import github.xzynine.superislandui.floating.common.superIslandCardColor
import github.xzynine.superislandui.floating.smallisland.compose.collapsedCapsuleColor
import kotlinx.coroutines.delay
import notifyrelay.base.util.BatteryIconConverter
import notifyrelay.desktop.platform.DesktopOverlaySettings
import notifyrelay.domain.feature.notification.superisland.replica.ReplicaTiming
import notifyrelay.overlay.api.BatteryDevice
import notifyrelay.shared.ui.common.deviceIconFontFamily
import top.yukonga.miuix.kmp.basic.Text
import kotlin.time.Duration.Companion.milliseconds

/** 电池汇总岛展开后的自动收起时长。 */
private val BATTERY_EXPAND_MS = ReplicaTiming.EXPANDED_DURATION_MS

/** 设备条目之间的横向间距：按基准比例推导。 */
private val BATTERY_ITEM_GAP = IslandMetrics.BUTTON_SIZE * IslandMetrics.BUTTON_GAP_RATIO

/** 展开态内容宽度上限：随内容收缩，不撑满整行。 */
private val BATTERY_EXPANDED_MAX_WIDTH = IslandMetrics.BASE_UNIT * 4.2f

/** 展开态上下内边距。 */
private val BATTERY_CONTENT_PADDING_V = IslandMetrics.BASE_UNIT * 0.06f

/** 收起态上下内边距：与胶囊高度成比例。 */
private val BATTERY_CAPSULE_PADDING_V = IslandMetrics.BASE_UNIT * 0.09f

/** 收起态宽度上限。 */
private val BATTERY_CAPSULE_MAX_WIDTH = IslandMetrics.BASE_UNIT * 3.2f

/** 电量图标相对字号的放大倍数：字形比文本高，需相应放大才与文本等高。 */
private const val GLYPH_SCALE = 1.35f

/** 汇总岛在可交互区域集合中的键。 */
private const val BATTERY_REGION_KEY = "battery-island"

/**
 * 设备电池汇总岛。
 *
 * 所有电池设备合并为一条与超级岛同形的卡片。折叠态以设备名与电量图标为外显内容、
 * 不给具体电量值，设备名超宽时滚动显示；展开态补上电量值。充电状态由电量图标的字形
 * 与颜色表达，不再单列文本。
 * 电量、充电状态或在线状态变化时展开 [BATTERY_EXPAND_MS]，无可用设备时不绘制。
 *
 * 尺寸与字号全部由 [IslandMetrics] 推导，跟随卡片基准缩放，不再写死宽高。
 *
 * @param interactiveEnabled 开启时点击胶囊可手动展开
 * @param interactiveRegions 可交互区域集合，供原生层切换点击穿透
 */
@Composable
internal fun BatteryIslandCard(
    interactiveEnabled: Boolean = false,
    interactiveRegions: androidx.compose.runtime.snapshots.SnapshotStateMap<String, java.awt.Rectangle>? = null,
) {
    val revision = DesktopOverlaySettings.revision.value
    val enabled = remember(revision) { DesktopOverlaySettings.batteryEnabled }
    val hideDisconnected = remember(revision) { DesktopOverlaySettings.batteryHideWhenDisconnected }
    if (!enabled) return

    val devices = visibleBatteryDevices(hideDisconnected)
    if (devices.isEmpty()) return

    // 电量、充电状态或在线状态变化均视为一次更新：重新展开并重置计时
    val batteryKey =
        devices.joinToString("|") { it.deviceId + ":" + it.batteryPercent + ":" + it.statusRaw + ":" + it.online }
    var expanded by remember { mutableStateOf(false) }
    var expandGeneration by remember { mutableLongStateOf(0L) }
    LaunchedEffect(batteryKey, expandGeneration) {
        expanded = true
        delay(BATTERY_EXPAND_MS.milliseconds)
        expanded = false
    }

    // 收起态可点击：登记可交互区域，鼠标移入时关闭点击穿透才能收到点击
    val regionKey = BATTERY_REGION_KEY
    val clickable = interactiveEnabled && interactiveRegions != null
    DisposableEffect(regionKey, clickable) {
        onDispose { interactiveRegions?.remove(regionKey) }
    }
    val regionModifier =
        if (clickable) {
            Modifier.trackInteractiveRegion(interactiveRegions, regionKey)
        } else {
            Modifier
        }

    SuperIslandExpandableCard(
        expanded = expanded,
        expandedBackgroundColor = superIslandCardColor(isOverlapping = false),
        collapsedBackgroundColor = collapsedCapsuleColor(isOverlapping = false),
        modifier = regionModifier,
        expandedCornerRadius = SUPER_ISLAND_CARD_CORNER_RADIUS,
        expandedContent = {
            // 展开态宽度随内容收缩到上限内：撑满整行会让两侧留白显得过大
            Row(
                modifier =
                    Modifier
                        .widthIn(max = BATTERY_EXPANDED_MAX_WIDTH)
                        .then(
                            if (interactiveEnabled) {
                                Modifier.clickable { expanded = false }
                            } else {
                                Modifier
                            },
                        ).padding(vertical = BATTERY_CONTENT_PADDING_V),
                horizontalArrangement = Arrangement.spacedBy(BATTERY_ITEM_GAP),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                devices.forEach { device ->
                    ExpandedBatteryDeviceItem(device)
                }
            }
        },
        collapsedContent = {
            // 收起态补上下内边距：没有它胶囊会被内容压到最矮；宽度给上限，多设备时不无限拉长
            Box(
                Modifier
                    .widthIn(max = BATTERY_CAPSULE_MAX_WIDTH)
                    .then(
                        if (interactiveEnabled) {
                            Modifier.clickable { expandGeneration++ }
                        } else {
                            Modifier
                        },
                    ).padding(vertical = BATTERY_CAPSULE_PADDING_V),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(BATTERY_ITEM_GAP),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    devices.forEach { device ->
                        CollapsedBatteryDeviceItem(device)
                    }
                }
            }
        },
    )
}

/** 展开态设备条目：设备名在上，电量图标 + 百分比在下。 */
@Composable
private fun ExpandedBatteryDeviceItem(device: BatteryDevice) {
    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(IslandMetrics.BODY_FONT.value.dp * 0.15f),
    ) {
        Text(
            text = device.deviceName,
            color = Color(0xCCFFFFFF),
            fontSize = IslandMetrics.CAPTION_FONT,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(IslandMetrics.BODY_FONT.value.dp * 0.3f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = batterySummaryGlyph(device),
                color = batterySummaryColor(device),
                fontSize = glyphFontSize(IslandMetrics.BODY_FONT),
                fontFamily = deviceIconFontFamily(),
            )
            Text(
                text = batteryPercentLabel(device),
                color = Color.White,
                fontSize = IslandMetrics.BODY_FONT,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

/**
 * 折叠态设备条目：设备名与电量图标外显，不显示具体电量值。
 *
 * 设备名在分配到的宽度内滚动显示，不再固定宽度。
 */
@Composable
private fun CollapsedBatteryDeviceItem(device: BatteryDevice) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(IslandMetrics.BODY_FONT.value.dp * 0.3f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = batterySummaryGlyph(device),
            color = batterySummaryColor(device),
            fontSize = glyphFontSize(IslandMetrics.BODY_FONT),
            fontFamily = deviceIconFontFamily(),
        )
        AutoScrollText(
            text = device.deviceName,
            style = TextStyle(fontSize = IslandMetrics.BODY_FONT),
            color = Color(0xE6FFFFFF),
            baseSpeedPxPerSec = 60f,
            pauseMillis = 0,
            endPauseMillis = 800,
            maxWidth =
                with(androidx.compose.ui.platform.LocalDensity.current) {
                    (IslandMetrics.BASE_UNIT * 1.2f).toPx()
                }.toInt(),
        )
    }
}

/** 电量字形字号：字形本身比文本高，放大后才与文本等高。 */
private fun glyphFontSize(textSize: TextUnit): TextUnit = (textSize.value * GLYPH_SCALE).sp

/**
 * 汇总岛当前要显示的设备。
 *
 * 直接读设备快照而不经缓存：快照变化时调用方需要重新组合。
 *
 * @param hideDisconnected 是否隐藏离线设备
 */
internal fun visibleBatteryDevices(hideDisconnected: Boolean): List<BatteryDevice> =
    DesktopOverlayStore.batteryDevices.value.filter { device ->
        !hideDisconnected || device.online
    }

/** 电量文案：无电量数据时用占位符，设备名另有位置，不在此重复。 */
private fun batteryPercentLabel(device: BatteryDevice): String = if (device.batteryPercent >= 0) device.batteryPercent.toString() + "%" else "--"

/**
 * 电池设备的电量字形与颜色。
 *
 * 无电量数据时由转换器给出满格未充电字形与未知色；充电中颜色恒为绿色。
 */
private fun batterySummary(device: BatteryDevice): Pair<String, Color> =
    BatteryIconConverter.glyphAndColor(
        batteryLevel = if (device.hasBattery) device.batteryPercent else -1,
        charging = device.isCharging,
    )

/** 电池设备电量图标；无电量数据时用满格未充电字形。 */
internal fun batterySummaryGlyph(device: BatteryDevice): String = batterySummary(device).first

/** 电池设备电量图标与电量文本的颜色：无电量固定灰色，其余按电量分档，充电中恒为绿色。 */
internal fun batterySummaryColor(device: BatteryDevice): Color = batterySummary(device).second
