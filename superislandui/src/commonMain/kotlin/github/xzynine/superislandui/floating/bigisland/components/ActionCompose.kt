package github.xzynine.superislandui.floating.bigisland.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import github.xzynine.superislandui.floating.common.CircularProgressCompose
import github.xzynine.superislandui.floating.common.IslandMetrics
import github.xzynine.superislandui.floating.common.rememberSuperIslandImagePainter
import github.xzynine.superislandui.floating.common.resolveIconUrl
import github.xzynine.superislandui.model.components.ActionInfo
import notifyrelay.base.util.ColorUtils
import top.yukonga.miuix.kmp.basic.Text

/**
 * 操作按钮（actions）：按模板分圆形按钮、进度按钮与文字按钮三类。
 *
 * 形状由「有无图标」决定而不是只看 type：模板里圆形按钮的圆就是图标本身，
 * 只有文字时是圆角矩形胶囊。圆形按钮与进度按钮可占 1-3 个并排在右侧。
 *
 * 尺寸不写死：按钮等分所在行的可用宽度，高度取分到的宽度并受上限约束，
 * 字号由高度推导。这样三个按钮并排也不会超出卡片被裁掉。
 */
@Composable
fun ActionCompose(
    actions: List<ActionInfo>,
    picMap: Map<String, String>? = null,
) {
    // 空按钮不参与排布，否则会白占一份宽度
    val visible = actions.filter { !it.actionIcon.isNullOrBlank() || !it.actionTitle.isNullOrBlank() }
    if (visible.isEmpty()) return

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val slot = (maxWidth - ACTION_GAP * (visible.size - 1)) / visible.size
        val buttonSize = slot.coerceAtMost(ACTION_MAX_SIZE)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ACTION_GAP, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            visible.forEach { action ->
                when {
                    action.type == 1 -> ProgressAction(action, buttonSize)
                    action.type == 2 -> TextAction(action, buttonSize)
                    action.actionIcon.isNullOrBlank() -> TextAction(action, buttonSize)
                    else -> CircleAction(action, picMap, buttonSize)
                }
            }
        }
    }
}

/** 圆形按钮：图标填满圆形底色，无图标时以按钮文字代替。 */
@Composable
private fun CircleAction(
    action: ActionInfo,
    picMap: Map<String, String>?,
    size: Dp,
) {
    val bg =
        Color(
            ColorUtils.parseColor(action.actionBgColor)
                ?: ColorUtils.parseColor(action.actionBgColorDark)
                ?: 0xFF575757.toInt(),
        )
    val iconUrl = resolveIconUrl(picMap, action.actionIcon ?: action.actionIconDark)
    val painter = iconUrl?.takeIf { it.isNotBlank() }?.let { rememberSuperIslandImagePainter(it) }
    Box(
        modifier =
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        if (painter != null) {
            // 图标即按钮本体：铺满整个圆，底色只在其透明处透出
            Image(
                painter = painter,
                contentDescription = null,
                modifier = Modifier.size(size).clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        } else {
            action.actionTitle?.let {
                Text(
                    text = it,
                    color = Color(ColorUtils.parseColor(action.actionTitleColor) ?: 0xFFFFFFFF.toInt()),
                    fontSize = (size.value * IslandMetrics.BUTTON_TEXT_RATIO).sp,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 进度按钮：圆形进度环内放图标。 */
@Composable
private fun ProgressAction(
    action: ActionInfo,
    size: Dp,
) {
    val bg =
        Color(
            ColorUtils.parseColor(action.actionBgColor)
                ?: ColorUtils.parseColor(action.actionBgColorDark)
                ?: 0xFF575757.toInt(),
        )
    val progress = action.progressInfo
    val reach = Color(ColorUtils.parseColor(progress?.colorProgress) ?: 0xFF3482FF.toInt())
    Box(
        modifier =
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        if (progress != null) {
            CircularProgressCompose(
                progress = progress.progress,
                colorReach = reach,
                colorUnReach = reach.copy(alpha = 0.25f),
                strokeWidth = size * IslandMetrics.PROGRESS_STROKE_RATIO,
                size = size,
                isCCW = progress.isCCW == true,
            )
        }
    }
}

/**
 * 文字按钮：圆角矩形胶囊，宽度随文案伸缩、高度与圆形按钮一致。
 *
 * 圆角取高度的一半，两端呈半圆但整体不是正圆。文字过长时按可用宽度压缩字号，
 * 不靠固定内边距把按钮撑到卡片外。
 */
@Composable
private fun TextAction(
    action: ActionInfo,
    size: Dp,
) {
    val bg =
        Color(
            ColorUtils.parseColor(action.actionBgColor)
                ?: ColorUtils.parseColor(action.actionBgColorDark)
                ?: 0xFF3482FF.toInt(),
        )
    action.actionTitle?.let { title ->
        Box(
            modifier =
                Modifier
                    .height(size)
                    .clip(RoundedCornerShape(size / 2))
                    .background(bg)
                    .padding(horizontal = size * IslandMetrics.BUTTON_PADDING_RATIO),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = title,
                color = Color(ColorUtils.parseColor(action.actionTitleColor) ?: 0xFFFFFFFF.toInt()),
                fontSize = (size.value * IslandMetrics.BUTTON_TEXT_RATIO).sp,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
    }
}

/** 按钮等分宽度后的尺寸上限：取基准推导值。 */
private val ACTION_MAX_SIZE = IslandMetrics.BUTTON_SIZE

/** 按钮之间的间距：按基准比例。 */
private val ACTION_GAP = IslandMetrics.BUTTON_SIZE * IslandMetrics.BUTTON_GAP_RATIO
