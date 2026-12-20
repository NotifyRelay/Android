package com.xzyht.notifyrelay.superislandui.ui.island.big

import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.base.util.image.SuperIslandImageUtils
import com.xzyht.notifyrelay.superislandui.island.model.component.TimerInfo
import com.xzyht.notifyrelay.superislandui.island.model.template.HighlightInfo
import com.xzyht.notifyrelay.superislandui.island.model.template.pickTextColor
import com.xzyht.notifyrelay.superislandui.ui.island.common.CommonImageCompose
import com.xzyht.notifyrelay.superislandui.ui.island.common.IslandGap
import com.xzyht.notifyrelay.superislandui.ui.island.common.IslandMetrics
import com.xzyht.notifyrelay.superislandui.ui.island.common.rememberSuperIslandImagePainter
import com.xzyht.notifyrelay.superislandui.ui.island.common.rememberTimerText
import top.yukonga.miuix.kmp.basic.Text

/**
 * 强调图文组件（highlightInfo）Compose 实现
 * 版式（MD 结构图）：强调文本 | 辅助文本1 | 功能图标 | 辅助文本2，同一行
 * 强调文本支持计时器
 */
@Composable
fun HighlightInfoCompose(
    highlightInfo: HighlightInfo,
    picMap: Map<String, String>?,
) {
    val iconKey = selectIconKey(highlightInfo)
    val hasIcon = !iconKey.isNullOrEmpty()

    val preferDark = isSystemInDarkTheme()
    val primaryColor =
        pickTextColor(highlightInfo.colors.title, highlightInfo.colors.titleDark, preferDark, 0xFFFFFFFF.toInt())
    val primaryText =
        listOfNotNull(highlightInfo.title, highlightInfo.content, highlightInfo.subContent)
            .firstOrNull { it.isNotBlank() }
    val timerInfo = highlightInfo.timerInfo
    // 计时器渲染时，主文本被计时器文本取代，primaryText 实际不渲染；
    // 去重基准应设为 null，避免 content/subContent 被误判为「与 primaryText 重复」而跳过。
    val renderedPrimaryText = if (timerInfo != null && !highlightInfo.iconOnly) null else primaryText

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 强调文本（支持计时器）
        if (timerInfo != null && !highlightInfo.iconOnly) {
            TimerText(timerInfo, primaryColor)
        } else {
            primaryText?.let {
                Text(
                    text = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString(it),
                    color = Color(primaryColor),
                    fontSize = IslandMetrics.TITLE_FONT,
                    fontWeight = FontWeight.Light,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
        }

        // 辅助文本1（content）：type=1 表示隐藏它（模板约定）
        highlightInfo.content
            ?.takeIf { highlightInfo.type != 1 }
            ?.takeIf { it.isNotBlank() && it != renderedPrimaryText }
            ?.let {
                Text(
                    text = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString(it),
                    color =
                        Color(
                            pickTextColor(
                                highlightInfo.colors.content,
                                highlightInfo.colors.contentDark,
                                preferDark,
                                0xFFDDDDDD.toInt(),
                            ),
                        ),
                    fontSize = IslandMetrics.BODY_FONT,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }

        // 功能图标（picFunction）：与辅助文本之间留间隔，模板中两者不相贴
        if (hasIcon) {
            Spacer(modifier = Modifier.width(IslandGap.Icon))
            CommonImageCompose(
                picKey = iconKey,
                picMap = picMap,
                size = IslandMetrics.ICON_SIZE * 1.35f,
                isFocusIcon = false,
                contentDescription = null,
            )
        }

        // 辅助文本2（subContent）
        highlightInfo.subContent
            ?.takeIf { it.isNotBlank() && it != renderedPrimaryText }
            ?.let {
                Text(
                    text = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString(it),
                    color =
                        Color(
                            pickTextColor(
                                highlightInfo.colors.subContent,
                                highlightInfo.colors.subContentDark,
                                preferDark,
                                0xFF9EA3FF.toInt(),
                            ),
                        ),
                    fontSize = IslandMetrics.BODY_FONT,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }

        // 大岛区域左右图片（仅当显式提供时渲染，避免与功能图标重复）
        if (!highlightInfo.iconOnly) {
            val leftImageUrl = highlightInfo.bigImageLeft?.let { picMap?.get(it) }
            val rightImageUrl = highlightInfo.bigImageRight?.let { picMap?.get(it) }
            if (leftImageUrl != null || rightImageUrl != null) {
                Spacer(modifier = Modifier.width(IslandGap.Inline))
                leftImageUrl?.let { rememberSuperIslandImagePainter(it) }?.let {
                    BigAreaImage(it)
                }
                rightImageUrl?.let { rememberSuperIslandImagePainter(it) }?.let {
                    BigAreaImage(it, showLeftMargin = true)
                }
            }
        }
    }
}

@Composable
private fun BigAreaImage(
    painter: Painter,
    showLeftMargin: Boolean = false,
) {
    val size = IslandMetrics.BUTTON_SIZE
    val modifier = if (showLeftMargin) Modifier.padding(start = 6.dp) else Modifier

    Image(
        painter = painter,
        contentDescription = null,
        modifier = modifier.size(size),
    )
}

@Composable
private fun TimerText(
    timerInfo: TimerInfo,
    colorInt: Int,
) {
    Text(
        text = rememberTimerText(timerInfo),
        fontSize = IslandMetrics.TITLE_FONT,
        fontWeight = FontWeight.Light,
        color = Color(colorInt),
        modifier = Modifier.padding(end = 8.dp),
    )
}

private fun selectIconKey(highlightInfo: HighlightInfo): String? {
    // 功能图标（CommonImageCompose）只应使用 picFunction / picFunctionDark。
    // bigImageLeft / bigImageRight 由下方的 BigAreaImage 负责渲染（尺寸与语义都不同），
    // 若在此处参与候选会导致同一张图被渲染两次（功能图标 + 大区图）。
    val candidates = mutableListOf<String>()
    candidates.add(highlightInfo.picFunction ?: "")
    candidates.add(highlightInfo.picFunctionDark ?: "")
    return candidates.firstOrNull { it.isNotBlank() }
}
