package com.xzyht.notifyrelay.superislandui.ui.island.big

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.base.util.image.SuperIslandImageUtils
import com.xzyht.notifyrelay.base.util.text.ColorUtils
import com.xzyht.notifyrelay.superislandui.island.model.template.PicInfo
import com.xzyht.notifyrelay.superislandui.ui.island.common.CommonImageCompose
import com.xzyht.notifyrelay.superislandui.ui.island.common.IslandGap
import com.xzyht.notifyrelay.superislandui.ui.island.common.IslandImageTextRow
import com.xzyht.notifyrelay.superislandui.ui.island.common.IslandMetrics
import top.yukonga.miuix.kmp.basic.Text

/**
 * 识别图形组件：按类型分别渲染。
 *
 * - type=1 应用图标 / type=2 middle / type=3 large：只有图形，图形本身即内容
 * - type=5 倒计时带图：倒计时数字在左、图片在右（模板 p042）
 *
 * @param picInfo 识别图形数据
 * @param picMap 图片键值表
 */
@Composable
fun PicInfoCompose(
    picInfo: PicInfo,
    picMap: Map<String, String>?,
) {
    if (picInfo.type == PIC_TYPE_COUNTDOWN) {
        // 倒计时带图：数字与图片并排，图形尺寸小于数字行高
        Row(verticalAlignment = Alignment.CenterVertically) {
            picInfo.title?.let {
                Text(
                    text = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString(it),
                    color = Color(ColorUtils.parseColor(picInfo.colorTitle) ?: 0xFFFFFFFF.toInt()),
                    fontSize = IslandMetrics.TITLE_FONT,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.width(IslandGap.Inline))
            }
            CommonImageCompose(
                picKey = picInfo.pic,
                picMap = picMap,
                size = COUNTDOWN_ICON_SIZE,
                isFocusIcon = false,
                contentDescription = null,
            )
        }
        return
    }

    picInfo.title?.let { title ->
        IslandImageTextRow(
            iconKey = picInfo.pic,
            text = title,
            color = Color(ColorUtils.parseColor(picInfo.colorTitle) ?: 0xFFFFFFFF.toInt()),
            iconSize = PLAIN_ICON_SIZE,
            iconCorner = PLAIN_ICON_CORNER,
            textFontSize = IslandMetrics.TITLE_FONT,
            picMap = picMap,
        )
    } ?: CommonImageCompose(
        picKey = picInfo.pic,
        picMap = picMap,
        size = PLAIN_ICON_SIZE,
        isFocusIcon = false,
        contentDescription = null,
    )
}

/** 模板中倒计时带图组件的固定类型值。 */
private const val PIC_TYPE_COUNTDOWN = 5

/** 倒计时带图的图片边长：小于数字行高。 */
private val COUNTDOWN_ICON_SIZE = 28.dp

/** 单一图形组件的边长。 */
private val PLAIN_ICON_SIZE = 48.dp

/** 单一图形组件的圆角：边长的四分之一。 */
private val PLAIN_ICON_CORNER = 12.dp
