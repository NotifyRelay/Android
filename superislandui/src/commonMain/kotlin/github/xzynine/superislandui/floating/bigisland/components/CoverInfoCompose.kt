package github.xzynine.superislandui.floating.bigisland.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import github.xzynine.superislandui.floating.common.rememberSuperIslandImagePainter
import github.xzynine.superislandui.floating.common.resolveIconUrl
import github.xzynine.superislandui.model.templates.CoverInfo
import notifyrelay.base.util.ColorUtils
import notifyrelay.base.util.SuperIslandImageUtils
import top.yukonga.miuix.kmp.basic.Text

/** 封面图宽度。 */
private val COVER_WIDTH = 60.dp

/** 封面图高度。 */
private val COVER_HEIGHT = 80.dp

/** 封面图圆角：取短边的四分之一。 */
private val COVER_CORNER = 15.dp

/**
 * 封面组件（coverInfo）Compose 实现（OS3 模板 19）
 * 封面图（picCover，与文本整体纵向居中）+ 主要文本（title）+ 次要文本1（content）+ 次要文本2（subContent）
 * 封面图建议像素不小于 224*288（3:4），此处按 60dp x 80dp 渲染
 */
@Composable
fun CoverInfoCompose(
    coverInfo: CoverInfo,
    picMap: Map<String, String>? = null,
) {
    val preferDark = isSystemInDarkTheme()

    Row(
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 封面图：与文本整体纵向居中
        val coverKey = coverInfo.picCover
        var finalCoverUrl: String? = resolveIconUrl(picMap, coverKey)
        if (finalCoverUrl.isNullOrEmpty() && picMap != null) {
            finalCoverUrl = SuperIslandImageUtils.resolveFallbackIconUrl(picMap)
        }

        if (!finalCoverUrl.isNullOrEmpty()) {
            val painter = rememberSuperIslandImagePainter(finalCoverUrl)
            painter?.let {
                Image(
                    painter = it,
                    contentDescription = null,
                    modifier =
                        Modifier
                            .padding(end = 8.dp)
                            .size(width = COVER_WIDTH, height = COVER_HEIGHT)
                            .clip(RoundedCornerShape(COVER_CORNER)),
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            coverInfo.title?.let { text ->
                Text(
                    text = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString(text),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    color =
                        Color(
                            (if (preferDark) ColorUtils.parseColor(coverInfo.colorTitleDark) else ColorUtils.parseColor(coverInfo.colorTitle))
                                ?: 0xFFFFFFFF.toInt(),
                        ),
                    maxLines = 1,
                )
            }
            coverInfo.content?.let { text ->
                Text(
                    text = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString(text),
                    fontSize = 14.sp,
                    color =
                        Color(
                            (if (preferDark) ColorUtils.parseColor(coverInfo.colorContentDark) else ColorUtils.parseColor(coverInfo.colorContent))
                                ?: 0xFFDDDDDD.toInt(),
                        ),
                    maxLines = 1,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            coverInfo.subContent?.let { text ->
                Text(
                    text = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString(text),
                    fontSize = 14.sp,
                    color =
                        Color(
                            (if (preferDark) ColorUtils.parseColor(coverInfo.colorSubContentDark) else ColorUtils.parseColor(coverInfo.colorSubContent))
                                ?: 0xFFDDDDDD.toInt(),
                        ),
                    maxLines = 1,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}
