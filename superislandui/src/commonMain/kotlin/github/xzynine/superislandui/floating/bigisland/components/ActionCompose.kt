package github.xzynine.superislandui.floating.bigisland.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
 * 圆形按钮与进度按钮占 1-3 个并排在右侧；文字按钮只有一个，且不与其它按钮并用。
 */
@Composable
fun ActionCompose(
    actions: List<ActionInfo>,
    picMap: Map<String, String>? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.forEachIndexed { index, action ->
            if (index > 0) {
                Box(Modifier.padding(start = ACTION_GAP))
            }
            when (action.type) {
                2 -> TextAction(action)
                1 -> ProgressAction(action)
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
                    fontSize = 14.sp,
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
            )
        }
    }
}

/** 文字按钮：圆角胶囊，只有一个，不与其它按钮并用。 */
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
                    .clip(CircleShape)
                    .background(bg)
                    .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Text(
                text = it,
                color = Color(ColorUtils.parseColor(action.actionTitleColor) ?: 0xFFFFFFFF.toInt()),
                fontSize = 15.sp,
            )
        }
    }
}

/** 圆形按钮边长。 */
private val ACTION_SIZE = 56.dp

/** 按钮之间的间距。 */
private val ACTION_GAP = 12.dp
