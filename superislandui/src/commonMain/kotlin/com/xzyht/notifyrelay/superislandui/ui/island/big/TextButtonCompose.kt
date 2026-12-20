package com.xzyht.notifyrelay.superislandui.ui.island.big

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.base.util.text.ColorUtils
import com.xzyht.notifyrelay.superislandui.island.model.component.TextButton
import com.xzyht.notifyrelay.superislandui.ui.island.common.IslandMetrics
import top.yukonga.miuix.kmp.basic.Text

/**
 * 文字按钮（textButton）：1-2 个圆角胶囊按钮并排。
 *
 * 按钮文本与底色取 actionInfo 的自定义字段，缺省时用系统主色蓝。
 */
@Composable
fun TextButtonCompose(textButton: TextButton) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TEXT_BUTTON_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        textButton.actions.forEach { action ->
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
                            .weight(1f)
                            .clip(CircleShape)
                            .background(bg)
                            .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = title,
                        color = Color(ColorUtils.parseColor(action.actionTitleColor) ?: 0xFFFFFFFF.toInt()),
                        fontSize = IslandMetrics.BODY_FONT,
                    )
                }
            }
        }
    }
}

/** 文字按钮之间的间距：范例左右两个胶囊之间留有明显空隙。 */
private val TEXT_BUTTON_GAP = 24.dp
