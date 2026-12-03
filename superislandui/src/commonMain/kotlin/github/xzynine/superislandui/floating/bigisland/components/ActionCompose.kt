package github.xzynine.superislandui.floating.bigisland.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import github.xzynine.superislandui.floating.common.CircularProgressCompose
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
 */
@Composable
fun ActionCompose(
    actions: List<ActionInfo>,
    picMap: Map<String, String>? = null,
) {
    Row(
        // 按钮组总在所在行的右端：卡片右侧是操作区，左侧留给内容
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.forEachIndexed { index, action ->
            if (index > 0) {
                Box(Modifier.padding(start = ACTION_GAP))
            }
            when {
                // 空按钮（无图标、无文字）不占位：否则只剩一个圆形底色，看着像识别图形
                action.actionIcon.isNullOrBlank() && action.actionTitle.isNullOrBlank() -> Unit
                // 进度按钮与文字按钮固定按 type 渲染
                action.type == 1 -> ProgressAction(action)
                action.type == 2 -> TextAction(action)
                // 普通按钮：有图标才是圆形按钮，只有文字同样落成圆角矩形胶囊。
                // 媒体通知的按钮常常只带 actionTitle，此时画圆会把文字挤成一团
                action.actionIcon.isNullOrBlank() -> TextAction(action)
                else -> CircleAction(action, picMap)
            }
        }
    }
}

/** 圆形按钮：图标填满圆形底色，无图标时以按钮文字代替。 */
@Composable
private fun CircleAction(
    action: ActionInfo,
    picMap: Map<String, String>?,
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
                .size(ACTION_SIZE)
                .clip(CircleShape)
                .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        if (painter != null) {
            // 图标即按钮本体：铺满整个圆，底色只在其透明处透出
            Image(
                painter = painter,
                contentDescription = null,
                modifier = Modifier.size(ACTION_SIZE).clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        } else {
            action.actionTitle?.let {
                Text(
                    text = it,
                    color = Color(ColorUtils.parseColor(action.actionTitleColor) ?: 0xFFFFFFFF.toInt()),
                    fontSize = 13.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 进度按钮：圆形进度环内放图标。 */
@Composable
private fun ProgressAction(action: ActionInfo) {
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
                .size(ACTION_SIZE)
                .clip(CircleShape)
                .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        if (progress != null) {
            CircularProgressCompose(
                progress = progress.progress,
                colorReach = reach,
                colorUnReach = reach.copy(alpha = 0.25f),
                strokeWidth = 3.dp,
                size = ACTION_SIZE,
                isCCW = progress.isCCW == true,
            )
        }
    }
}

/**
 * 文字按钮：圆角矩形，只有一个，不与其它按钮并用。
 *
 * 模板 p047 里文字按钮是右侧的圆角矩形，高度与圆形按钮一致、宽度随文案伸缩，
 * 圆角取高度的一半形成胶囊端，而不是正圆。
 */
@Composable
private fun TextAction(action: ActionInfo) {
    val bg =
        Color(
            ColorUtils.parseColor(action.actionBgColor)
                ?: ColorUtils.parseColor(action.actionBgColorDark)
                ?: 0xFF3482FF.toInt(),
        )
    action.actionTitle?.let {
        Box(
            modifier =
                Modifier
                    .height(ACTION_SIZE)
                    // 圆角取高度的一半：两端呈半圆，整体是圆角矩形而非正圆
                    .clip(RoundedCornerShape(ACTION_SIZE / 2))
                    .background(bg)
                    .padding(horizontal = TEXT_ACTION_HORIZONTAL_PADDING),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = it,
                color = Color(ColorUtils.parseColor(action.actionTitleColor) ?: 0xFFFFFFFF.toInt()),
                fontSize = 17.sp,
                maxLines = 1,
            )
        }
    }
}

/** 文字按钮左右内边距。 */
private val TEXT_ACTION_HORIZONTAL_PADDING = 24.dp

/** 圆形按钮边长。 */
private val ACTION_SIZE = 56.dp

/**
 * 按钮之间的间距。
 *
 * 模板没有给出该数值，取卡片内容留白的一半，使按钮组内部的疏密小于内容与边框的距离。
 */
private val ACTION_GAP = 12.dp
