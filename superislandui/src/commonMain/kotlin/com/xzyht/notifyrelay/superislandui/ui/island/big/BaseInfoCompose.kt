package com.xzyht.notifyrelay.superislandui.ui.island.big

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.base.util.image.SuperIslandImageUtils
import com.xzyht.notifyrelay.base.util.text.ColorUtils
import com.xzyht.notifyrelay.superislandui.island.model.template.BaseInfo
import com.xzyht.notifyrelay.superislandui.ui.island.common.CommonImageCompose
import com.xzyht.notifyrelay.superislandui.ui.island.common.IslandMetrics
import top.yukonga.miuix.kmp.basic.Text

/**
 * BaseInfo的Compose实现
 * 支持文本组件1（type=1）和文本组件2（type=2）
 */
@Composable
fun BaseInfoCompose(
    baseInfo: BaseInfo,
    picMap: Map<String, String>?,
) {
    val preferDark = isSystemInDarkTheme()

    // 模板给每段文本都准备了深浅两套颜色，取色统一走这里
    fun pick(
        light: String?,
        dark: String?,
        fallback: Int,
    ): Color = Color((if (preferDark) ColorUtils.parseColor(dark) else ColorUtils.parseColor(light)) ?: fallback)

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .wrapContentHeight(),
    ) {
        val hasSecondary = baseInfo.content != null || baseInfo.subContent != null || baseInfo.picFunction != null
        val hasMain = baseInfo.title != null || baseInfo.subTitle != null || baseInfo.extraTitle != null || baseInfo.specialTitle != null

        if (baseInfo.type == 1) {
            if (hasSecondary) {
                SecondaryTextRow(baseInfo = baseInfo, picMap = picMap, pick = ::pick, preferDark = preferDark)
            }
            if (hasSecondary && hasMain) {
                RowGap()
            }
            if (hasMain) {
                MainTextRow(baseInfo = baseInfo, pick = ::pick)
            }
        } else {
            if (hasMain) {
                MainTextRow(baseInfo = baseInfo, pick = ::pick)
            }
            if (hasSecondary && hasMain) {
                RowGap()
            }
            if (hasSecondary) {
                SecondaryTextRow(baseInfo = baseInfo, picMap = picMap, pick = ::pick, preferDark = preferDark)
            }
        }
    }
}

/**
 * 取功能图标的实际键：深色主题优先 `picFunctionDark`，未提供时退回浅色那张。
 *
 * @param light 浅色主题图标键
 * @param dark 深色主题图标键
 * @param preferDark 当前是否深色主题
 */
private fun resolveFunctionIcon(
    light: String?,
    dark: String?,
    preferDark: Boolean,
): String? = if (preferDark) (dark ?: light) else light

@Composable
private fun MainTextRow(
    baseInfo: BaseInfo,
    pick: (String?, String?, Int) -> Color,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .wrapContentHeight(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        baseInfo.title?.let {
            Text(
                text = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString(it),
                color = pick(baseInfo.colorTitle, baseInfo.colorTitleDark, 0xFFFFFFFF.toInt()),
                fontSize = IslandMetrics.TITLE_FONT,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.wrapContentWidth(),
            )
        }

        if (baseInfo.showDivider == true && baseInfo.title != null && (baseInfo.subTitle != null || baseInfo.extraTitle != null || baseInfo.specialTitle != null)) {
            VerticalDivider(fontSize = IslandMetrics.TITLE_FONT)
        }

        baseInfo.subTitle?.let {
            Text(
                text = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString(it),
                color = pick(baseInfo.colorSubTitle, baseInfo.colorSubTitleDark, 0xFFFFFFFF.toInt()),
                fontSize = IslandMetrics.TITLE_FONT,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.wrapContentWidth(),
            )
        }

        baseInfo.extraTitle?.let {
            if (baseInfo.subTitle != null) {
                Spacer(modifier = Modifier.width(IslandMetrics.BASE_UNIT * 0.083f))
            }
            Text(
                text = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString(it),
                color = pick(baseInfo.colorExtraTitle, baseInfo.colorExtraTitleDark, 0xFFFFFFFF.toInt()),
                fontSize = IslandMetrics.BODY_FONT,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.wrapContentWidth(),
            )
        }

        baseInfo.specialTitle?.let {
            if (baseInfo.extraTitle != null || baseInfo.subTitle != null) {
                Spacer(modifier = Modifier.width(IslandMetrics.BASE_UNIT * 0.083f))
            }
            Text(
                text = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString(it),
                color = pick(baseInfo.colorSpecialTitle, baseInfo.colorSpecialTitleDark, 0xFFFFFFFF.toInt()),
                fontSize = IslandMetrics.CAPTION_FONT,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .wrapContentWidth()
                        .background(
                            color = pick(baseInfo.colorSpecialBg, baseInfo.colorSpecialBgDark, 0xFFDDDDDD.toInt()),
                            shape = RoundedCornerShape(4.dp),
                        ).padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

/**
 * 间隔符号：竖线，左右各留 8dp。
 *
 * 字号跟随所在行，使竖线高度与同行的文本视觉对齐。
 *
 * @param fontSize 竖线字号，取同行主文本的字号
 */
@Composable
private fun VerticalDivider(fontSize: TextUnit) {
    Spacer(modifier = Modifier.width(IslandMetrics.BASE_UNIT * 0.083f))
    Text(
        text = "|",
        color = Color(0x66FFFFFF),
        fontSize = fontSize,
        modifier = Modifier.wrapContentWidth(),
    )
    Spacer(modifier = Modifier.width(IslandMetrics.BASE_UNIT * 0.083f))
}

@Composable
private fun SecondaryTextRow(
    baseInfo: BaseInfo,
    picMap: Map<String, String>?,
    pick: (String?, String?, Int) -> Color,
    preferDark: Boolean,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .wrapContentHeight(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        baseInfo.content?.let {
            Text(
                text = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString(it),
                color = pick(baseInfo.colorContent, baseInfo.colorContentDark, 0xFFDDDDDD.toInt()),
                fontSize = IslandMetrics.BODY_FONT,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.wrapContentWidth(),
            )
        }

        baseInfo.subContent?.let {
            if (baseInfo.content != null) {
                if (baseInfo.showContentDivider == true) {
                    VerticalDivider(fontSize = IslandMetrics.BODY_FONT)
                } else {
                    Spacer(modifier = Modifier.width(IslandMetrics.BASE_UNIT * 0.083f))
                }
            }
            Text(
                text = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString(it),
                color = pick(baseInfo.colorSubContent, baseInfo.colorSubContentDark, 0xFFDDDDDD.toInt()),
                fontSize = IslandMetrics.BODY_FONT,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.wrapContentWidth(),
            )
        }

        baseInfo.picFunction?.let {
            if (baseInfo.content != null || baseInfo.subContent != null) {
                Spacer(modifier = Modifier.width(IslandMetrics.BASE_UNIT * 0.083f))
            }
            CommonImageCompose(
                picKey = resolveFunctionIcon(baseInfo.picFunction, baseInfo.picFunctionDark, preferDark),
                picMap = picMap,
                size = IslandMetrics.ICON_SIZE,
                isFocusIcon = false,
                contentDescription = null,
            )
        }
    }
}

/** 主要文本行与次要文本行之间的行距；两行之间不放分割线，间隔符号只出现在行内。 */
@Composable
private fun RowGap() {
    Spacer(modifier = Modifier.height(IslandMetrics.BASE_UNIT * 0.042f))
}
