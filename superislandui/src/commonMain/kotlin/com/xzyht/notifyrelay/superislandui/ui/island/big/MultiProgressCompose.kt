package com.xzyht.notifyrelay.superislandui.ui.island.big

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.base.util.text.ColorUtils
import com.xzyht.notifyrelay.superislandui.island.model.component.MultiProgressInfo
import com.xzyht.notifyrelay.superislandui.ui.island.common.IslandMetrics
import top.yukonga.miuix.kmp.basic.Text

private const val DEFAULT_MULTI_PROGRESS_COLOR = 0xFF3482FF.toInt()
private const val DEFAULT_NODE_COUNT = 3

/** 进度条高度。 */
private val MULTI_BAR_HEIGHT = 8.dp

/** 节点直径。 */
private val MULTI_NODE_SIZE = 16.dp

/** 描述文本的最小宽度。 */
private val MULTI_TITLE_MIN_WIDTH = 72.dp

/** 描述文本与进度条之间的间距。 */
private val MULTI_TITLE_GAP = 12.dp

/**
 * 多进度条组件（进度组件3）：描述文本 + 分段进度条 + 节点。
 *
 * 描述文本与进度条同一行、纵向居中；进度条按节点数量均分成若干段，已达部分按颜色填充，
 * 节点与进度条同色，均分落在段与段的分界上。
 */
@Composable
fun MultiProgressCompose(
    multiProgressInfo: MultiProgressInfo,
    modifier: Modifier = Modifier,
    picMap: Map<String, String>? = null,
    business: String? = null,
) {
    val primaryColor =
        Color(ColorUtils.parseColor(multiProgressInfo.color) ?: DEFAULT_MULTI_PROGRESS_COLOR)
    val points = multiProgressInfo.points ?: DEFAULT_NODE_COUNT
    val nodeCount = points.coerceIn(0, 4)
    val progress = multiProgressInfo.progress.coerceIn(0, 100) / 100f

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (multiProgressInfo.title.isNotEmpty()) {
            Text(
                text = multiProgressInfo.title,
                color = primaryColor,
                fontSize = IslandMetrics.BODY_FONT,
                maxLines = 1,
                modifier =
                    Modifier
                        .widthIn(min = MULTI_TITLE_MIN_WIDTH)
                        .padding(end = MULTI_TITLE_GAP),
            )
        }

        // 进度条 + 节点：节点均分在整条上，起点与终点各一个
        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .height(MULTI_NODE_SIZE),
            contentAlignment = Alignment.CenterStart,
        ) {
            // 槽
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(MULTI_BAR_HEIGHT)
                        .background(primaryColor.copy(alpha = 0.2f), RoundedCornerShape(MULTI_BAR_HEIGHT / 2)),
            )
            // 已达部分
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth(fraction = progress)
                        .height(MULTI_BAR_HEIGHT)
                        .background(primaryColor, RoundedCornerShape(MULTI_BAR_HEIGHT / 2)),
            )
            // 节点：数量为 n 时均匀分布 n 个
            if (nodeCount > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(nodeCount) { index ->
                        val reached = nodeCount == 1 || index.toFloat() / (nodeCount - 1) <= progress + 1e-4f
                        Box(
                            modifier =
                                Modifier
                                    .size(MULTI_NODE_SIZE)
                                    .background(
                                        color = if (reached) primaryColor else primaryColor.copy(alpha = 0.35f),
                                        shape = CircleShape,
                                    ),
                        )
                    }
                }
            }
        }
    }
}
