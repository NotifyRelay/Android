package github.xzynine.superislandui.floating.smallisland.compose

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import github.xzynine.superislandui.floating.common.CommonImageCompose
import github.xzynine.superislandui.floating.common.SummaryTextRow
import github.xzynine.superislandui.floating.smallisland.left.AComponent
import github.xzynine.superislandui.floating.smallisland.left.AImageText1
import github.xzynine.superislandui.floating.smallisland.left.AImageText5

/**
 * A区组件的Compose实现
 */
@Composable
fun ACompose(
    aComp: AComponent?,
    picMap: Map<String, String>?,
    highlightColor: Color? = null,
) {
    when (aComp) {
        is AImageText1 -> {
            // 图文组件1：有文本时图标略收，无文本时占满胶囊高度
            val hasText = !aComp.title.isNullOrBlank() || !aComp.content.isNullOrBlank()
            ACell(
                picKey = aComp.picKey,
                picMap = picMap,
                iconSize = if (hasText) 18.dp else 24.dp,
                title = aComp.title,
                content = aComp.content,
                highlight = aComp.showHighlightColor,
                highlightColor = highlightColor,
            )
        }

        is AImageText5 -> {
            // 图文组件5：图标 + 定宽大字（最多 3 个数字或 2 个汉字）+ 后置小字
            ACell(
                picKey = aComp.picKey,
                picMap = picMap,
                iconSize = 18.dp,
                title = aComp.title,
                content = aComp.content,
                highlight = aComp.showHighlightColor,
                highlightColor = highlightColor,
                fixedWidthTitle = true,
            )
        }

        null -> Unit
    }
}

/**
 * A 区单元格：图标 + 单行大字与小字。
 *
 * 两种图文组件的版式相同，差别只在图标尺寸，故共用同一段渲染。
 *
 * @param picKey 图标在 pics 中的键
 * @param picMap 图片键值表
 * @param iconSize 图标边长
 * @param title 大字
 * @param content 后置小字
 * @param highlight 是否使用强调色
 * @param highlightColor 强调色；为空时用默认强调色
 * @param fixedWidthTitle 大字是否按定宽显示（图文组件5 的约束：最多 3 个数字或 2 个汉字）
 */
@Composable
private fun ACell(
    picKey: String?,
    picMap: Map<String, String>?,
    iconSize: Dp,
    title: String?,
    content: String?,
    highlight: Boolean,
    highlightColor: Color?,
    fixedWidthTitle: Boolean = false,
) {
    Row(
        modifier = Modifier.wrapContentWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 焦点图标：picKey 为空时由 CommonImageCompose 自行挑兜底图标
        CommonImageCompose(
            picKey = picKey,
            picMap = picMap,
            size = iconSize,
            isFocusIcon = true,
            contentDescription = null,
        )
        Spacer(modifier = Modifier.width(6.dp))
        SummaryTextRow(
            title = title,
            content = content,
            titleFontSize = 15.sp,
            smallFontSize = 12.sp,
            titleColor = if (highlight) (highlightColor ?: Color(0xFF40C4FF)) else Color.White,
            fixedWidthTitle = fixedWidthTitle,
        )
    }
}
