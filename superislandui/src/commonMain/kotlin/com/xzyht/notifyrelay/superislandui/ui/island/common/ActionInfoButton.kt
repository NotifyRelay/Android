package com.xzyht.notifyrelay.superislandui.ui.island.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xzyht.notifyrelay.base.util.text.ColorUtils
import com.xzyht.notifyrelay.superislandui.island.model.component.ActionInfo
import top.yukonga.miuix.kmp.basic.Text

/**
 * 圆头图文按钮（actionInfo）：圆角背景 + 可选图标 + 文本
 * 供按钮组件2/3（hintInfo）、按钮组件5（highlightInfoV3）等复用
 */
@Composable
fun ActionInfoButton(
    action: ActionInfo,
    picMap: Map<String, String>? = null,
) {
    val preferDark = isSystemInDarkTheme()

    val iconKey = if (preferDark) action.actionIconDark ?: action.actionIcon else action.actionIcon
    var iconUrl: String? = resolveIconUrl(picMap, iconKey)
    if (iconUrl.isNullOrEmpty()) {
        iconUrl = resolveIconUrl(picMap, action.actionIcon)
    }

    val titleColor =
        Color(
            (if (preferDark) ColorUtils.parseColor(action.actionTitleColorDark) else ColorUtils.parseColor(action.actionTitleColor))
                ?: 0xFFFFFFFF.toInt(),
        )
    val bgColor =
        Color(
            (if (preferDark) ColorUtils.parseColor(action.actionBgColorDark) else ColorUtils.parseColor(action.actionBgColor))
                ?: 0xFF3482FF.toInt(),
        )

    Row(
        modifier =
            Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(bgColor)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (!iconUrl.isNullOrEmpty()) {
            val painter = rememberSuperIslandImagePainter(iconUrl)
            painter?.let {
                Image(
                    painter = it,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        action.actionTitle?.let { title ->
            Text(
                text = title,
                color = titleColor,
                fontSize = 13.sp,
                modifier = if (!iconUrl.isNullOrEmpty()) Modifier.padding(start = 4.dp) else Modifier,
            )
        }
    }
}
