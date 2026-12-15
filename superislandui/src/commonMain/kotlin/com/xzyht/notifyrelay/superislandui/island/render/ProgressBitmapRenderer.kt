package com.xzyht.notifyrelay.superislandui.island.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.util.text.ColorUtils
import com.xzyht.notifyrelay.base.util.time.measureTime

/**
 * 环形进度位图渲染器。
 *
 * 位图由 [BitmapPool] 的缓存池复用；颜色解析失败时回退默认色。
 * 进度超出 0..100 返回 null；绘制期异常记录日志后返回 null。
 */
object ProgressBitmapRenderer {
    private const val TAG = "BitmapUtils"

    private const val PROGRESS_SIZE = 100
    private const val PROGRESS_STROKE_WIDTH = 10f

    private const val DEFAULT_UNREACH_COLOR = "#888888"
    private const val DEFAULT_REACH_COLOR = "#00FF00"
    private const val FALLBACK_UNREACH_ARGB = 0xFF888888.toInt()
    private const val FALLBACK_REACH_ARGB = 0xFF00FF00.toInt()

    /**
     * 将进度数据转换为环形进度圈位图。
     *
     * @param progress 进度值 (0-100)
     * @param colorReach 已达到部分的颜色
     * @param colorUnReach 未达到部分的颜色
     * @param isCCW 是否逆时针绘制
     * @return 生成的位图，失败返回 null
     */
    fun progressToBitmap(
        progress: Int,
        colorReach: String? = null,
        colorUnReach: String? = null,
        isCCW: Boolean = false,
    ): ImageBitmap? =
        measureTime(TAG, "progressToBitmap") {
            try {
                if (progress !in 0..100) {
                    Logger.w(TAG, "进度值无效，progress=$progress")
                    return@measureTime null
                }

                val bitmap = BitmapPool.acquire(PROGRESS_SIZE, PROGRESS_SIZE)
                val colorUnReachArg = resolveColor(colorUnReach, DEFAULT_UNREACH_COLOR, FALLBACK_UNREACH_ARGB, "未达到部分")
                val colorReachArg = resolveColor(colorReach, DEFAULT_REACH_COLOR, FALLBACK_REACH_ARGB, "已达到部分")

                BitmapPool.drawBitmapContents(Canvas(bitmap), PROGRESS_SIZE, PROGRESS_SIZE) {
                    val size = PROGRESS_SIZE.toFloat()
                    val stroke = PROGRESS_STROKE_WIDTH
                    val radius = (size - stroke) / 2f
                    val sweepAngle = (progress / 100f) * 360f
                    val startAngle = if (isCCW) 90f else -90f

                    drawCircle(
                        color = Color(colorUnReachArg),
                        radius = radius,
                        center = Offset(size / 2f, size / 2f),
                        style = Stroke(width = stroke),
                    )
                    drawArc(
                        color = Color(colorReachArg),
                        startAngle = startAngle,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        topLeft = Offset((size - radius * 2) / 2f, (size - radius * 2) / 2f),
                        size = Size(radius * 2, radius * 2),
                        style = Stroke(width = stroke),
                    )
                }

                Logger.d(TAG, "生成进度位图成功，进度: $progress%")
                return@measureTime bitmap
            } catch (e: Exception) {
                Logger.w(TAG, "生成进度位图失败: ${e.message}", e)
                return@measureTime null
            }
        }

    private fun resolveColor(
        text: String?,
        defaultText: String,
        fallbackArgb: Int,
        label: String,
    ): Int {
        if (text != null) {
            val parsed = ColorUtils.parseColor(text)
            if (parsed != null) return parsed
            Logger.w(TAG, "解析$label 颜色失败: $text")
        }
        return ColorUtils.parseColor(defaultText) ?: fallbackArgb
    }
}
