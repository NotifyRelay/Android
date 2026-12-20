package com.xzyht.notifyrelay.superislandui.ui.island.big

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.base.util.image.SuperIslandImageUtils
import com.xzyht.notifyrelay.superislandui.island.model.template.HighlightInfoV3
import com.xzyht.notifyrelay.superislandui.ui.island.common.ActionInfoButton
import com.xzyht.notifyrelay.superislandui.ui.island.common.IslandColor
import com.xzyht.notifyrelay.superislandui.ui.island.common.IslandGap
import com.xzyht.notifyrelay.superislandui.ui.island.common.IslandMetrics
import top.yukonga.miuix.kmp.basic.Text

/**
 * 按钮组件5（highlightInfoV3）Compose 实现（OS3 模板 17 / 18 / 19）
 * 高亮文本（primaryText）+ 补充文本（secondaryText，可划线）+ 文字标签（highLightText 圆角标签）
 * + 圆头图文按钮（actionInfo）
 */
@Composable
fun HighlightInfoV3Compose(
    highlightInfoV3: HighlightInfoV3,
    picMap: Map<String, String>? = null,
) {
    val preferDark = isSystemInDarkTheme()

    val primaryColor = IslandColor.pick(highlightInfoV3.primaryColor, highlightInfoV3.primaryColorDark, preferDark, 0xFFFFFFFF.toInt())
    val secondaryColor = IslandColor.pick(highlightInfoV3.secondaryColor, highlightInfoV3.secondaryColorDark, preferDark, 0xFFDDDDDD.toInt())

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 左侧文本区：高亮文本 + 补充文本 + 文字标签（同一行）
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 高亮文本
            highlightInfoV3.primaryText?.let { text ->
                Text(
                    text = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString(text),
                    color = primaryColor,
                    fontSize = IslandMetrics.BODY_FONT,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
            // 补充文本（可划线）
            highlightInfoV3.secondaryText?.let { text ->
                Text(
                    text = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString(text),
                    color = secondaryColor,
                    fontSize = IslandMetrics.BODY_FONT,
                    style =
                        if (highlightInfoV3.showSecondaryLine) {
                            TextStyle(textDecoration = TextDecoration.LineThrough)
                        } else {
                            TextStyle.Default
                        },
                    maxLines = 1,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            // 文字标签：圆角小标签（同一行）
            highlightInfoV3.highLightText?.let { label ->
                val labelTextColor = IslandColor.pick(highlightInfoV3.highLightTextColor, highlightInfoV3.highLightTextColorDark, preferDark, 0xFFFFFFFF.toInt())
                val labelBgColor = IslandColor.pick(highlightInfoV3.highLightbgColor, highlightInfoV3.highLightbgColorDark, preferDark, 0x333482FF)
                Text(
                    text = label,
                    color = labelTextColor,
                    fontSize = IslandMetrics.CAPTION_FONT,
                    maxLines = 1,
                    modifier =
                        Modifier
                            .padding(start = 8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(labelBgColor)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }

        // 右侧圆头图文按钮
        highlightInfoV3.actionInfo?.let { action ->
            Spacer(modifier = Modifier.width(IslandGap.Inline))
            ActionInfoButton(action = action, picMap = picMap)
        }
    }
}
