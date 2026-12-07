package com.xzyht.notifyrelay.desktop.overlay

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.superislandui.island.model.core.ParamV2
import com.xzyht.notifyrelay.superislandui.island.model.core.parseParamV2
import com.xzyht.notifyrelay.superislandui.island.render.LocalSuperIslandReceivedAtMs
import com.xzyht.notifyrelay.superislandui.ui.island.big.SuperIslandTemplateCompose
import com.xzyht.notifyrelay.superislandui.ui.island.common.SUPER_ISLAND_CARD_CORNER_RADIUS
import com.xzyht.notifyrelay.superislandui.ui.island.common.SuperIslandExpandableCard
import com.xzyht.notifyrelay.superislandui.ui.island.common.parseIslandColor
import com.xzyht.notifyrelay.superislandui.ui.island.common.superIslandCardColor
import com.xzyht.notifyrelay.superislandui.ui.island.small.BigIslandCollapsedCompose
import com.xzyht.notifyrelay.superislandui.ui.island.small.collapsedCapsuleColor
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.awt.Rectangle
import kotlin.math.roundToInt

/** 展开态卡片宽度（与媒体卡同宽）。 */
private val SUPER_ISLAND_CARD_WIDTH = 420.dp

// 时长不在此定义：见 ReplicaTiming，两端共用同一份时限契约。

/** bgInfo.type=2：背景图只铺右侧。 */
private const val BG_INFO_TYPE_RIGHT = 2

/** 仅摘要显示的业务标识（手电筒）：不展开为大岛。 */
private const val BUSINESS_SUMMARY_ONLY = "miui_flashlight"

/**
 * 超级岛卡片。
 *
 * 展开态按 paramV2 选择对应的渲染方式（媒体大岛 / 摘要区 A-B / 模板组件），
 * 超时后收起为摘要胶囊；内容（标题/正文/paramV2）变化时重新展开并重置计时。
 */
@Composable
internal fun SuperIslandCard(
    entry: SuperIslandEntry,
    interactiveEnabled: Boolean = false,
    regions: SnapshotStateMap<String, Rectangle>? = null,
) {
    val paramV2 = remember(entry.paramV2Raw) { parseParamV2OrNull(entry.paramV2Raw) }
    // 仅摘要类（如手电筒）不展开：与 Android FloatingWindowManager 的 summaryOnly 同口径
    val summaryOnly =
        paramV2?.business == BUSINESS_SUMMARY_ONLY ||
            entry.paramV2Raw?.contains(BUSINESS_SUMMARY_ONLY) == true
    // 展开态由 SuperIslandExpansionState 统一持有：计时与通知卡片走同一条 OverlayClock，
    // 不在此用 remember + delay——那会在录制器重建时被清空且协程被取消。
    val expansion = SuperIslandExpansionHolder.stateFor(entry.sourceKey)
    // 不在 onDispose 里释放：录制器重建也会触发释放，计时随之归零。
    // 状态跟随条目本身，由 Store 在条目被移除时清理。
    val expanded = expansion.isExpanded(summaryOnly)

    val regionKey = "super-" + entry.sourceKey
    DisposableEffect(regionKey) {
        onDispose { regions?.remove(regionKey) }
    }
    val regionModifier =
        if (interactiveEnabled && regions != null) {
            Modifier.onGloballyPositioned { coords ->
                val pos = coords.localToRoot(Offset.Zero)
                val sz = coords.size
                regions[regionKey] =
                    Rectangle(
                        pos.x.roundToInt(),
                        pos.y.roundToInt(),
                        sz.width,
                        sz.height,
                    )
            }
        } else {
            Modifier
        }

    // 摘要胶囊的入参解析只随内容变化重算：形变期间两态内容同时组合
    val bigIsland = remember(entry.paramV2Raw) { extractBigIsland(entry.paramV2Raw) }
    // 强调色与模板背景都来自 param_island / bgInfo，随内容变化重算
    val highlightColor = remember(entry.paramV2Raw) { parseIslandColor(paramV2?.paramIsland?.highlightColor) }
    val bgInfo = paramV2?.bgInfo

    // 计时器基准取内容变化时刻：载荷里的计时字段只在该时刻重新生成，
    // 保活重发的同一份载荷不改变基准；对端时钟偏差因此不进入显示值
    CompositionLocalProvider(LocalSuperIslandReceivedAtMs provides entry.updatedAt) {
        // 展开与收起共用折叠态底色：背景由容器单层绘制，组件自身不再画表面
        SuperIslandExpandableCard(
            expanded = expanded,
            expandedBackgroundColor = parseIslandColor(bgInfo?.colorBg) ?: superIslandCardColor(isOverlapping = false),
            collapsedBackgroundColor = collapsedCapsuleColor(isOverlapping = false),
            modifier = Modifier.then(regionModifier),
            backgroundPic = bgInfo?.picBg,
            backgroundPicMap = entry.pics,
            backgroundPicRightSide = bgInfo?.type == BG_INFO_TYPE_RIGHT,
            expandedCornerRadius = SUPER_ISLAND_CARD_CORNER_RADIUS,
            showBorder = false,
            showShadow = false,
            expandedContent = { ExpandedSuperIslandCard(entry, paramV2) },
            collapsedContent = {
                Box(
                    Modifier.then(
                        if (interactiveEnabled) {
                            Modifier.clickable { expansion.expand() }
                        } else {
                            Modifier
                        },
                    ),
                ) {
                    BigIslandCollapsedCompose(
                        bigIsland = bigIsland,
                        picMap = entry.pics,
                        fallbackTitle = entry.title,
                        fallbackContent = entry.text,
                        picFunction = paramV2?.picFunction,
                        aodPic = paramV2?.aodPic,
                        highlightColor = highlightColor,
                        drawSurface = false,
                    )
                }
            },
        )
    }
}

/** 展开态：复用共享的超级岛总装（媒体大岛 / 摘要区 / 模板组件）。 */
@Composable
private fun ExpandedSuperIslandCard(
    entry: SuperIslandEntry,
    paramV2: ParamV2?,
) {
    // 共享总装内部用 fillMaxWidth，叠加层里需自行限定卡片宽度
    Box(Modifier.width(SUPER_ISLAND_CARD_WIDTH)) {
        SuperIslandTemplateCompose(
            paramV2 = paramV2,
            picMap = entry.pics,
            fallbackTitle = entry.title,
            fallbackContent = entry.text,
            mediaAppName = entry.deviceName,
            mediaControlsVisible = false,
            drawSurface = false,
        )
    }
}

/** 解析 paramV2；失败或为空时返回 null。 */
private fun parseParamV2OrNull(raw: String?): ParamV2? {
    if (raw.isNullOrBlank()) return null
    return runCatching { parseParamV2(raw) }.getOrNull()
}

/** 从 paramV2 原始 JSON 中取 bigIslandArea 子树，供摘要胶囊渲染。 */
private fun extractBigIsland(raw: String?): JsonObject? {
    if (raw.isNullOrBlank()) return null
    val root = runCatching { Json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return null
    val island =
        (root["param_island"] ?: root["paramIsland"] ?: root["islandParam"])?.let {
            runCatching { it.jsonObject }.getOrNull()
        } ?: return null
    return (island["bigIslandArea"] ?: island["bigIsland"])?.let {
        runCatching { it.jsonObject }.getOrNull()
    }
}
