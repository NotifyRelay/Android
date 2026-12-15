package com.xzyht.notifyrelay.superislandui.island.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.util.time.measureTime
import kotlin.text.iterator

/**
 * 文本位图渲染器。
 *
 * 位图尺寸与字号以像素计，结果由 [BitmapPool] 的缓存池复用；
 * 空白文本、无效尺寸及绘制期的参数或状态异常返回 null，不抛出。
 */
object TextBitmapRenderer {
    private const val TAG = "BitmapUtils"

    private const val DEFAULT_FONT_SIZE = 40f
    private const val FONT_SIZE_SCALE = 2f
    private const val EQUIVALENT_LENGTH_BASE = 2f
    private const val EQUIVALENT_LENGTH_STEP = 0.1f
    private const val MIN_FONT_SCALE = 0.5f
    private const val MIN_TEXT_SCALE_X = 0.5f

    private const val MAX_BITMAP_SIZE = 500
    private const val MAX_TEXT_LENGTH_FOR_ALBUM = 6

    private const val HEIGHT_PADDING = 10
    private const val ALBUM_HEIGHT_PADDING = 10
    private const val LEFT_PADDING = 10f
    private const val ALBUM_DRAW_X = 5f
    private const val ALBUM_DRAW_Y = 5f
    private const val ALBUM_TEXT_SPACING = 15f
    private const val ALBUM_FIXED_PADDING = 20
    private const val ALBUM_FIXED_PADDING_F = 20f

    /**
     * 将文本转换为位图。
     *
     * @param text 要转换的文本
     * @param forceFontSize 强制字体大小，null 表示使用默认大小
     * @param albumBitmap 专辑图，可为 null
     * @param textMeasurer 文本度量器；由调用方注入（commonMain 无法自建字体解析器）
     * @return 生成的位图，失败返回 null
     */
    fun textToBitmap(
        text: String,
        textMeasurer: TextMeasurer,
        forceFontSize: Float? = null,
        albumBitmap: ImageBitmap? = null,
    ): ImageBitmap? =
        measureTime(TAG, "textToBitmap") {
            try {
                if (text.isBlank()) {
                    Logger.w(TAG, "文本为空，无法生成位图")
                    return@measureTime null
                }

                val measurer = textMeasurer
                val fontSize = (forceFontSize ?: DEFAULT_FONT_SIZE) * FONT_SIZE_SCALE

                // 字符权重缓存
                val charWeightCache = mutableMapOf<Char, Float>()

                fun calculateEquivalentLength(target: String): Float {
                    var length = 0f
                    for (char in target) {
                        length += charWeightCache.getOrPut(char) { if (char in 'a'..'z') 0.5f else 1f }
                    }
                    return length
                }

                val textEquivalentLength = calculateEquivalentLength(text)
                var currentFontSize = fontSize
                if (textEquivalentLength > EQUIVALENT_LENGTH_BASE) {
                    val scaleFactor = 1.0f - (textEquivalentLength - EQUIVALENT_LENGTH_BASE) * EQUIVALENT_LENGTH_STEP
                    currentFontSize = fontSize * scaleFactor.coerceAtLeast(MIN_FONT_SCALE)
                }

                val metrics = measurer.measureTextMetrics(text, currentFontSize, 1f)
                val baseline = -metrics.ascent
                var textWidth = metrics.width
                val height = (baseline + metrics.descent + HEIGHT_PADDING).toInt()

                // 计算真实的专辑图宽度
                var scaledAlbumWidth = 0
                val albumHeight = height - ALBUM_HEIGHT_PADDING
                if (albumBitmap != null) {
                    val albumSourceHeight = albumBitmap.height
                    if (albumHeight > 0 && albumSourceHeight > 0) {
                        val scaleFactor = albumHeight.toFloat() / albumSourceHeight
                        scaledAlbumWidth = (albumBitmap.width * scaleFactor).toInt()
                    }
                }

                val widthWithAlbum = (textWidth + scaledAlbumWidth + ALBUM_FIXED_PADDING).toInt()
                val widthWithoutAlbum = (textWidth + LEFT_PADDING).toInt()

                if (widthWithoutAlbum <= 0 || height <= 0) {
                    Logger.w(TAG, "文本位图尺寸无效，width=$widthWithoutAlbum, height=$height")
                    return@measureTime null
                }

                val shouldAddAlbum =
                    albumBitmap != null &&
                        scaledAlbumWidth > 0 &&
                        widthWithAlbum <= MAX_BITMAP_SIZE &&
                        text.length <= MAX_TEXT_LENGTH_FOR_ALBUM

                var finalWidth = if (shouldAddAlbum) widthWithAlbum else widthWithoutAlbum
                finalWidth = finalWidth.coerceAtMost(MAX_BITMAP_SIZE)
                val finalHeight = height.coerceAtMost(MAX_BITMAP_SIZE)

                // 文本超出 finalWidth 可用区时横向压缩，下限 MIN_TEXT_SCALE_X
                val availableTextWidth =
                    if (shouldAddAlbum) {
                        finalWidth - scaledAlbumWidth - ALBUM_FIXED_PADDING_F
                    } else {
                        finalWidth - LEFT_PADDING
                    }
                var textScaleX = 1f
                if (textWidth > availableTextWidth && textWidth > 0f) {
                    textScaleX = (availableTextWidth / textWidth).coerceAtLeast(MIN_TEXT_SCALE_X)
                    textWidth = measurer.measureTextMetrics(text, currentFontSize, textScaleX).width
                }

                val image = BitmapPool.acquire(finalWidth, finalHeight)
                BitmapPool.drawBitmapContents(Canvas(image), finalWidth, finalHeight) {
                    if (shouldAddAlbum) {
                        drawImage(
                            image = albumBitmap,
                            srcOffset = IntOffset.Zero,
                            srcSize =
                                IntSize(albumBitmap.width, albumBitmap.height),
                            dstOffset =
                                IntOffset(ALBUM_DRAW_X.toInt(), ALBUM_DRAW_Y.toInt()),
                            dstSize =
                                IntSize(scaledAlbumWidth, albumHeight),
                        )
                    }
                    val textX = if (shouldAddAlbum) scaledAlbumWidth + ALBUM_TEXT_SPACING else LEFT_PADDING
                    val layout =
                        measurer.measure(
                            text = text,
                            style =
                                TextStyle(
                                    fontSize = currentFontSize.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                ),
                            constraints =
                                Constraints(maxWidth = Int.MAX_VALUE, maxHeight = Int.MAX_VALUE),
                        )
                    // topLeft 为文本布局左上角；纵向偏移由 ALBUM_DRAW_Y 提供。
                    // 横向按 textScaleX 压缩，以 textX 为轴保持起始位置不变。
                    scale(scaleX = textScaleX, scaleY = 1f, pivot = Offset(textX, 0f)) {
                        drawText(
                            textLayoutResult = layout,
                            topLeft = Offset(textX, ALBUM_DRAW_Y),
                        )
                    }
                }

                Logger.d(TAG, "生成文本位图成功，尺寸: ${finalWidth}x$finalHeight")
                return@measureTime image
            } catch (e: IllegalArgumentException) {
                Logger.w(TAG, "生成文本位图失败: ${e.message}")
                return@measureTime null
            } catch (e: IllegalStateException) {
                Logger.w(TAG, "生成文本位图失败: ${e.message}")
                return@measureTime null
            }
        }

    /** 度量文本的 ascent / descent / width（像素）。 */
    private fun TextMeasurer.measureTextMetrics(
        text: String,
        fontSize: Float,
        textScaleX: Float,
    ): TextMetrics {
        val layout =
            measure(
                text = text,
                style = TextStyle(fontSize = fontSize.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.sp),
                constraints =
                    Constraints(maxWidth = Int.MAX_VALUE, maxHeight = Int.MAX_VALUE),
            )
        val ascent = if (layout.lineCount > 0) layout.getLineBaseline(0) - layout.getLineTop(0) else 0f
        return TextMetrics(
            ascent = -ascent,
            descent = layout.size.height - ascent,
            width = layout.size.width * textScaleX,
        )
    }

    /** 文本度量结果。ascent 为负值（基线上方），descent 为正值。 */
    private data class TextMetrics(
        val ascent: Float,
        val descent: Float,
        val width: Float,
    )
}
