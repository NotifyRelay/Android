package github.xzynine.superislandui.floating.smallisland.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import github.xzynine.superislandui.floating.smallisland.left.AImageText1
import github.xzynine.superislandui.floating.smallisland.right.BEmpty
import github.xzynine.superislandui.floating.smallisland.right.BTextInfo
import github.xzynine.superislandui.parser.parseAComponent
import github.xzynine.superislandui.parser.parseBComponent
import kotlinx.serialization.json.JsonObject

/**
 * 超级岛 摘要/收起态总装配渲染器：将 A区 与 B区 的组件解析并组装为一个横向容器
 * Compose实现版本
 *
 * @param drawSurface 是否自行绘制胶囊背景、描边与阴影；由外部形态变换容器统一绘制表面时传 false
 */
@Composable
fun BigIslandCollapsedCompose(
    bigIsland: JsonObject?,
    picMap: Map<String, String>? = null,
    fallbackTitle: String? = null,
    fallbackContent: String? = null,
    isOverlapping: Boolean = false,
    picFunction: String? = null,
    aodPic: String? = null,
    highlightColor: Color? = null,
    drawSurface: Boolean = true,
) {
    // 使用真正的圆角形状
    val roundedShape = RoundedCornerShape(COLLAPSED_CAPSULE_CORNER_RADIUS)

    // 根据重叠状态选择背景色
    val backgroundColor = collapsedCapsuleColor(isOverlapping)

    // 解析A区和B区组件，传入 picFunction 和 aodPic 作为 fallback
    // 解析器与入参同为 kotlinx JSON 树，无需再做文本往返转换
    var aComp = parseAComponent(bigIsland, picFunction, aodPic)
    var bComp = parseBComponent(bigIsland, picFunction, aodPic)

    // 如果A区组件为空，创建一个默认的AImageText1对象来显示兜底应用图标
    if (aComp == null) {
        aComp = AImageText1(picKey = null)
    }

    // 如果 B 为空且存在兜底文本，则用兜底文本填充 B
    val bIsEmptyInitial = (bComp is BEmpty)
    if (bIsEmptyInitial) {
        val titleOrNull = fallbackTitle?.takeIf { it.isNotBlank() }
        val contentOrNull = fallbackContent?.takeIf { it.isNotBlank() }
        if (titleOrNull != null || contentOrNull != null) {
            bComp =
                BTextInfo(
                    title = titleOrNull ?: contentOrNull.orEmpty(),
                    content = if (titleOrNull != null) contentOrNull else null,
                )
        }
    }

    // 主布局：保证长侧显示完全，加宽侧与链接处的空隙宽度
    Box(
        modifier =
            Modifier
                .then(
                    if (drawSurface) {
                        Modifier
                            .shadow(elevation = 6.dp, shape = roundedShape)
                            .background(
                                color = backgroundColor,
                                shape = roundedShape,
                            ).border(
                                width = 1.dp,
                                color = Color(0x80FFFFFF), // 半透明白色边框
                                shape = roundedShape,
                            ).clip(roundedShape)
                    } else {
                        Modifier
                    },
                ).padding(horizontal = COLLAPSED_HORIZONTAL_PADDING, vertical = COLLAPSED_VERTICAL_PADDING)
                .wrapContentWidth(),
    ) {
        // A 区贴左、B 区贴右：中间留出的宽度是摄像头与外圈留白，B 区不紧贴 A 区
        Row(
            modifier = Modifier.widthIn(min = COLLAPSED_CONTENT_MIN_WIDTH),
            verticalAlignment = Alignment.CenterVertically,
            // 剩余空间把两区推向两端；B 区自带左内边距保证最小间隔
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // 左侧：A区内容，保证显示完全
            Box(
                modifier = Modifier.wrapContentWidth(),
                contentAlignment = Alignment.CenterStart,
            ) {
                ACompose(aComp, picMap, highlightColor)
            }

            // 只有当B区存在内容时才显示 B 区；间距由 SpaceBetween 与最小内容宽度给出
            if (bComp != null && bComp !is BEmpty) {
                Box(
                    modifier =
                        Modifier
                            .wrapContentWidth()
                            .padding(start = COLLAPSED_MIN_GAP),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    BCompose(bComp, picMap, highlightColor)
                }
            }
        }
    }
}

/** 收起态胶囊的左右内边距。 */
private val COLLAPSED_HORIZONTAL_PADDING = 10.dp

/** 收起态胶囊的上下内边距：与 20dp 图标合成 40dp 胶囊高度。 */
private val COLLAPSED_VERTICAL_PADDING = 10.dp

/** A 区与 B 区之间的最小间隔：对应胶囊中部的摄像头缺口。 */
private val COLLAPSED_MIN_GAP = 32.dp

/** 收起态胶囊内容区最小宽度：不足时留白在 A/B 之间，B 区贴右。 */
private val COLLAPSED_CONTENT_MIN_WIDTH = 148.dp

/** 收起态胶囊的目标圆角：大于任意高度，由形状裁切为胶囊端部。 */
val COLLAPSED_CAPSULE_CORNER_RADIUS = 999.dp

/**
 * 收起态胶囊的表面色：重叠提示态为红色，常态为黑色。
 *
 * 形态变换容器以本函数返回值作唯一背景色，保证展开与收起共用同一底色。
 */
fun collapsedCapsuleColor(isOverlapping: Boolean): Color =
    if (isOverlapping) {
        Color(0xEEFF0000.toInt()) // 半透明红色
    } else {
        Color(0xFF000000.toInt()) // 不透明黑：厂商岛摘要态为实色底板
    }
