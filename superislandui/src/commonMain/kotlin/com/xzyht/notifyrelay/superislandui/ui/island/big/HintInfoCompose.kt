package com.xzyht.notifyrelay.superislandui.ui.island.big

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xzyht.notifyrelay.base.util.image.SuperIslandImageUtils
import com.xzyht.notifyrelay.base.util.text.ColorUtils
import com.xzyht.notifyrelay.superislandui.island.model.template.HintInfo
import com.xzyht.notifyrelay.superislandui.ui.island.common.ActionInfoButton
import com.xzyht.notifyrelay.superislandui.ui.island.common.IslandMetrics
import com.xzyht.notifyrelay.superislandui.ui.island.common.rememberSuperIslandImagePainter
import com.xzyht.notifyrelay.superislandui.ui.island.common.rememberTimerText
import com.xzyht.notifyrelay.superislandui.ui.island.common.resolveIconUrl
import top.yukonga.miuix.kmp.basic.Text

/**
 * 按钮组件2/3（hintInfo）Compose 实现，分割线由宿主在区域上方绘制。
 *
 * - 按钮组件2（type=2）：前置文本1/主要小文本1 与 前置文本2/主要小文本2 两列并排，右侧圆头图文按钮
 * - 按钮组件3（type=1）：主要文本 + 图文特殊标签（图标+文本+背景色），右侧圆头图文按钮
 */
@Composable
fun HintInfoCompose(
    hintInfo: HintInfo,
    picMap: Map<String, String>? = null,
) {
    val preferDark = isSystemInDarkTheme()

    fun colorOf(
        light: String?,
        dark: String?,
        fallback: Int,
    ): Color = Color((if (preferDark) ColorUtils.parseColor(dark) else ColorUtils.parseColor(light)) ?: fallback)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(HINT_COLUMN_GAP),
        ) {
            if (hintInfo.type == 1) {
                // 按钮组件3：主要文本；有计时信息时由计时文本取代
                hintInfo.timerInfo?.let { timer ->
                    Text(
                        text = rememberTimerText(timer),
                        color = colorOf(hintInfo.colorTitle, hintInfo.colorTitleDark, 0xFFFFFFFF.toInt()),
                        fontSize = IslandMetrics.BODY_FONT,
                        maxLines = 1,
                    )
                } ?: HtmlText(hintInfo.title, colorOf(hintInfo.colorTitle, hintInfo.colorTitleDark, 0xFFFFFFFF.toInt()), 16.sp)
                // 图文特殊标签（图标 + 文本 + 背景色）
                hintInfo.content?.let { label ->
                    val labelBg = Color(ColorUtils.parseColor(hintInfo.colorContentBg) ?: 0x333482FF)
                    Row(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(labelBg)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val iconUrl = resolveIconUrl(picMap, hintInfo.picContent)
                        if (!iconUrl.isNullOrEmpty()) {
                            rememberSuperIslandImagePainter(iconUrl)?.let {
                                Image(
                                    painter = it,
                                    contentDescription = null,
                                    modifier = Modifier.padding(end = 4.dp).size(14.dp),
                                )
                            }
                        }
                        Text(
                            text = label,
                            color = colorOf(hintInfo.colorContent, hintInfo.colorContentDark, 0xFFFFFFFF.toInt()),
                            fontSize = IslandMetrics.BODY_FONT,
                            maxLines = 1,
                        )
                    }
                }
            } else {
                // 按钮组件2：两列，每列「前置小字在上、主要小字在下」
                // 按钮组件2 的第一列：主要小文本同样可被计时信息取代
                HintColumn(
                    small = hintInfo.content,
                    smallColor = colorOf(hintInfo.colorContent, hintInfo.colorContentDark, 0xFF999999.toInt()),
                    main = hintInfo.timerInfo?.let { rememberTimerText(it) } ?: hintInfo.title,
                    mainColor = colorOf(hintInfo.colorTitle, hintInfo.colorTitleDark, 0xFFFFFFFF.toInt()),
                )
                HintColumn(
                    small = hintInfo.subContent,
                    smallColor = colorOf(hintInfo.colorSubContent, hintInfo.colorSubContentDark, 0xFF999999.toInt()),
                    main = hintInfo.subTitle,
                    mainColor = colorOf(hintInfo.colorSubTitle, hintInfo.colorSubTitleDark, 0xFFFFFFFF.toInt()),
                )
            }
        }

        // 圆头图文按钮
        hintInfo.actionInfo?.let { action ->
            Spacer(modifier = Modifier.width(IslandMetrics.BASE_UNIT * 0.125f))
            ActionInfoButton(action = action, picMap = picMap)
        }
    }
}

/**
 * 按钮组件2 的一列：前置小字在上、主要小字在下。
 *
 * 两段都为空时不占位，避免空列撑开间距。
 */
@Composable
private fun HintColumn(
    small: String?,
    smallColor: Color,
    main: String?,
    mainColor: Color,
) {
    if (small.isNullOrBlank() && main.isNullOrBlank()) return
    Column {
        HtmlText(small, smallColor, 12.sp)
        HtmlText(main, mainColor, 16.sp)
    }
}

/** 按钮组件2 两列之间的间距。 */
private val HINT_COLUMN_GAP = 24.dp

/**
 * 渲染单行文本；解析简单 HTML 标记。
 *
 * @param text 原始文本；为空时不渲染。
 * @param color 文本颜色。
 * @param fontSize 字号。
 * @param modifier 文本修饰符。
 */
@Composable
private fun HtmlText(
    text: String?,
    color: Color,
    fontSize: TextUnit = 12.sp,
    modifier: Modifier = Modifier,
) {
    text?.let {
        Text(
            text = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString(it),
            color = color,
            fontSize = fontSize,
            maxLines = 1,
            modifier = modifier,
        )
    }
}
