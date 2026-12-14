package com.xzyht.notifyrelay.superislandui.ui.island.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.xzyht.notifyrelay.superislandui.island.model.core.BgInfo
import com.xzyht.notifyrelay.superislandui.island.model.core.ParamV2
import com.xzyht.notifyrelay.superislandui.ui.island.big.SuperIslandTemplateCompose
import com.xzyht.notifyrelay.superislandui.ui.island.small.BigIslandCollapsedCompose
import com.xzyht.notifyrelay.superislandui.ui.island.small.collapsedCapsuleColor

/**
 * 超级岛卡片宿主：统一形变容器、底色解析、模板总装与摘要胶囊的装配。
 *
 * 两端只注入各自的状态来源、交互与回调；[expandedContent] 与 [collapsedContent] 为空时
 * 使用默认的 [SuperIslandTemplateCompose] 与 [BigIslandCollapsedCompose] 装配。
 *
 * @param expanded 目标展开态。
 * @param isOverlapping 是否处于重叠提示态。
 * @param paramV2 解析后的模板载荷。
 * @param picMap 图片键值表。
 * @param bgInfo 背景信息。
 * @param modifier 外框修饰符。
 * @param expandedContent 自定义展开态内容；null 时使用默认模板总装。
 * @param collapsedContent 自定义收起态内容；null 时使用默认摘要胶囊。
 */
@Composable
fun SuperIslandCardHost(
    expanded: Boolean,
    isOverlapping: Boolean,
    paramV2: ParamV2?,
    picMap: Map<String, String>?,
    bgInfo: BgInfo?,
    modifier: Modifier = Modifier,
    expandedContent: (@Composable () -> Unit)? = null,
    collapsedContent: (@Composable () -> Unit)? = null,
) {
    val expandedBackground = parseIslandColor(bgInfo?.colorBg) ?: superIslandCardColor(isOverlapping)
    val collapsedBackground = collapsedCapsuleColor(isOverlapping)
    SuperIslandExpandableCard(
        expanded = expanded,
        expandedBackgroundColor = expandedBackground,
        collapsedBackgroundColor = collapsedBackground,
        modifier = modifier,
        expandedCornerRadius = SUPER_ISLAND_CARD_CORNER_RADIUS,
        backgroundPic = bgInfo?.picBg,
        backgroundPicMap = picMap,
        backgroundPicRightSide = bgInfo?.type == 2,
        showBorder = false,
        showShadow = false,
        expandedContent =
            expandedContent ?: {
                SuperIslandTemplateCompose(
                    paramV2 = paramV2,
                    picMap = picMap,
                    drawSurface = false,
                )
            },
        collapsedContent =
            collapsedContent ?: {
                BigIslandCollapsedCompose(
                    bigIsland = null,
                    picMap = picMap,
                    drawSurface = false,
                )
            },
    )
}
