package com.xzyht.notifyrelay.feature.scrcpy

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.core.graphics.createBitmap
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.shared.feature.scrcpy.SharedScrcpyIcon
import kotlinx.coroutines.runBlocking
import kotlin.math.roundToInt

/**
 * 屏幕镜像图标的平台转换。
 *
 * 图标本体只存在于 :shared 的 composeResources（与应用图标同一份分发方式）；Android 的
 * 通知与快捷方式需要位图，这里把同一份矢量描绘成位图，不保存第二份资源。
 */
object ScrcpyIconBitmap {
    private const val TAG = "ScrcpyIconBitmap"

    /** 图标显示边长（dp）。 */
    private const val ICON_SIZE_DP = 48f

    @Volatile
    private var cached: Bitmap? = null

    /**
     * 取图标位图；同一进程内只绘制一次。
     *
     * @param context 用于换算屏幕密度
     * @return 位图；矢量不可解析时返回 null
     */
    fun get(context: Context): Bitmap? {
        cached?.let { return it }
        val size = (ICON_SIZE_DP * context.resources.displayMetrics.density).roundToInt().coerceAtLeast(1)
        val bitmap = render(size) ?: return null
        cached = bitmap
        return bitmap
    }

    /**
     * 把 :shared 的矢量图标描绘成位图。
     *
     * @param size 边长（像素）
     */
    private fun render(size: Int): Bitmap? {
        val bytes = runBlocking { SharedScrcpyIcon.bytes() } ?: return null
        val drawable =
            runCatching { Drawable.createFromStream(bytes.inputStream(), "ic_screen_mirroring") }
                .onFailure { Logger.w(TAG, "矢量图标解析失败", it) }
                .getOrNull() ?: return null
        return runCatching {
            createBitmap(size, size).also { bitmap ->
                drawable.setBounds(0, 0, size, size)
                drawable.draw(Canvas(bitmap))
            }
        }.onFailure { Logger.w(TAG, "矢量图标描绘失败", it) }.getOrNull()
    }
}
