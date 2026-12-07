package com.xzyht.notifyrelay.superislandui.ui.island.big

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import com.xzyht.notifyrelay.base.util.text.ColorUtils
import com.xzyht.notifyrelay.superislandui.island.model.component.ProgressInfo
import com.xzyht.notifyrelay.superislandui.ui.island.common.CommonImageCompose
import com.xzyht.notifyrelay.superislandui.ui.island.common.IslandMetrics
import kotlin.math.max

/** 进度条高度：按基准比例的细条。 */
private val BAR_HEIGHT = IslandMetrics.BASE_UNIT * 0.083f

/** 进度区容器高度：容纳前进图形。 */
private val CONTAINER_HEIGHT = IslandMetrics.BASE_UNIT * 0.5f

/** 前进图形边长。 */
private val FORWARD_SIZE = IslandMetrics.ICON_SIZE * 1.7f

/** 中间节点与目标点边长。 */
private val NODE_SIZE = IslandMetrics.ICON_SIZE * 1.35f
private const val MIDDLE_POSITION_RATIO = 0.5f // 中间节点位置（相对进度条）

/**
 * 进度组件 Compose 实现
 * - 进度组件1：带前进图形（picForward）+ 中间节点（picMiddle/picMiddleUnselected）
 *   + 目标点（picEnd/picEndUnselected）的进度条
 * - 进度组件2：不含任何图标，即普通进度条
 */
@Composable
fun ProgressCompose(
    progressInfo: ProgressInfo,
    picMap: Map<String, String>?,
) {
    val hasNodes =
        !progressInfo.picForward.isNullOrEmpty() ||
            !progressInfo.picMiddle.isNullOrEmpty() ||
            !progressInfo.picMiddleUnselected.isNullOrEmpty() ||
            !progressInfo.picEnd.isNullOrEmpty() ||
            !progressInfo.picEndUnselected.isNullOrEmpty()

    // 进度组件2：无任何图标，仅一条进度条
    if (!hasNodes) {
        val progressColor = Color(ColorUtils.parseColor(progressInfo.colorProgress) ?: 0xFF3482FF.toInt())
        // 未达到部分：协议只给一个结束色，用同色降透明度作槽色
        val trackColor =
            ColorUtils.parseColor(progressInfo.colorProgressEnd)?.let { Color(it) }
                ?: progressColor.copy(alpha = 0.25f)
        val ratio = progressInfo.progress.coerceIn(0, 100) / 100f
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(BAR_HEIGHT)
                    .background(trackColor, RoundedCornerShape(BAR_HEIGHT / 2)),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth(fraction = ratio)
                        .fillMaxHeight()
                        .background(progressColor, RoundedCornerShape(BAR_HEIGHT / 2)),
            )
        }
        return
    }

    // 进度组件1：带前进图形/中间节点/目标点
    val progressColor = Color(ColorUtils.parseColor(progressInfo.colorProgress) ?: 0xFF3482FF.toInt())
    val trackColor =
        ColorUtils.parseColor(progressInfo.colorProgressEnd)?.let { Color(it) }
            ?: progressColor.copy(alpha = 0.3f)
    val progressValue = progressInfo.progress.coerceIn(0, 100)
    val ratio = progressValue / 100f

    var containerWidth by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(CONTAINER_HEIGHT)
                .onSizeChanged { containerWidth = it.width.toFloat() },
    ) {
        // 进度条轨道
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(BAR_HEIGHT)
                    .align(Alignment.BottomCenter)
                    .background(trackColor, RoundedCornerShape(BAR_HEIGHT / 2)),
        )
        // 已完成进度
        Box(
            modifier =
                Modifier
                    .fillMaxWidth(fraction = ratio)
                    .height(BAR_HEIGHT)
                    .align(Alignment.BottomStart)
                    .background(progressColor, RoundedCornerShape(BAR_HEIGHT / 2)),
        )

        // 前进图形：位于当前进度位置
        val forwardKey = progressInfo.picForward
        if (!forwardKey.isNullOrEmpty() && progressValue in 1..99) {
            val forwardSize = FORWARD_SIZE
            val safeContainerWidth = max(containerWidth, 1f)
            val forwardSizePx = with(density) { forwardSize.toPx() }
            val halfPx = forwardSizePx / 2f
            val centerPx = safeContainerWidth * ratio
            val clampedCenterPx = centerPx.coerceIn(halfPx, max(halfPx, safeContainerWidth - halfPx))
            val leftDp = with(density) { (clampedCenterPx - halfPx).toDp() }
            Box(
                modifier =
                    Modifier
                        .size(forwardSize)
                        .align(Alignment.BottomStart)
                        .offset(x = leftDp),
            ) {
                CommonImageCompose(
                    picKey = forwardKey,
                    picMap = picMap,
                    size = forwardSize,
                    isFocusIcon = false,
                    contentDescription = null,
                )
            }
        }

        // 中间节点：进度通过用 picMiddle，未通过用 picMiddleUnselected
        val middleKey =
            if (progressValue >= (MIDDLE_POSITION_RATIO * 100).toInt()) {
                progressInfo.picMiddle ?: progressInfo.picMiddleUnselected
            } else {
                progressInfo.picMiddleUnselected ?: progressInfo.picMiddle
            }
        if (!middleKey.isNullOrEmpty()) {
            val middleSize = NODE_SIZE
            val leftDp =
                with(density) {
                    (containerWidth * MIDDLE_POSITION_RATIO - middleSize.toPx() / 2f).coerceAtLeast(0f).toDp()
                }
            Box(
                modifier =
                    Modifier
                        .size(middleSize)
                        .align(Alignment.BottomStart)
                        .offset(x = leftDp),
            ) {
                CommonImageCompose(
                    picKey = middleKey,
                    picMap = picMap,
                    size = middleSize,
                    isFocusIcon = false,
                    contentDescription = null,
                )
            }
        }

        // 目标点：进度通过用 picEnd，未通过用 picEndUnselected
        val endKey =
            if (progressValue >= 100) {
                progressInfo.picEnd ?: progressInfo.picEndUnselected
            } else {
                progressInfo.picEndUnselected ?: progressInfo.picEnd
            }
        if (!endKey.isNullOrEmpty()) {
            val endSize = NODE_SIZE
            Box(
                modifier =
                    Modifier
                        .size(endSize)
                        .align(Alignment.BottomEnd),
            ) {
                CommonImageCompose(
                    picKey = endKey,
                    picMap = picMap,
                    size = endSize,
                    isFocusIcon = false,
                    contentDescription = null,
                )
            }
        }
    }
}
