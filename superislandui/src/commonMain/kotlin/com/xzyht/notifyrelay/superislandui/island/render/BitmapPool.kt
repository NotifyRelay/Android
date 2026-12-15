package com.xzyht.notifyrelay.superislandui.island.render

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized

/**
 * 可复用位图缓存池。
 *
 * 按尺寸缓存最近取出的 [ImageBitmap]，文本与进度渲染器共用同一池；
 * 全部用 Compose 的 [ImageBitmap] 与 Canvas 绘制，不含平台分叉。
 * Android 侧在需要系统位图时用 `asAndroidBitmap()` 转换。
 * 取出的位图内容可能残留上次绘制结果，写入前由 [drawBitmapContents] 清空。
 */
object BitmapPool {
    private const val MAX_CACHE_SIZE = 10

    /** 绘制用的固定密度：位图尺寸与字号都以像素计，与设备无关。 */
    private val bitmapDensity = Density(density = 1f, fontScale = 1f)

    private val cacheLock = SynchronizedObject()

    private val bitmapCache = mutableMapOf<Int, MutableList<ImageBitmap>>()

    /** 取指定尺寸的位图；同尺寸有空闲缓存时复用，否则新建并登记。 */
    fun acquire(
        width: Int,
        height: Int,
    ): ImageBitmap =
        synchronized(cacheLock) {
            val key = width * 10000 + height
            val cached = bitmapCache[key]
            if (cached != null && cached.isNotEmpty()) {
                return@synchronized cached.removeAt(cached.size - 1)
            }
            val newBitmap = ImageBitmap(width, height)
            val list = bitmapCache.getOrPut(key) { mutableListOf() }
            list.add(newBitmap)
            if (list.size > MAX_CACHE_SIZE) {
                list.removeAt(0)
            }
            newBitmap
        }

    /** 清空缓存池，释放全部已缓存的位图引用。 */
    fun clear() {
        synchronized(cacheLock) {
            bitmapCache.clear()
        }
    }

    /** 在画布上清空上一张内容后执行绘制；[width] / [height] 为位图尺寸。 */
    internal fun drawBitmapContents(
        canvas: Canvas,
        width: Int,
        height: Int,
        block: DrawScope.() -> Unit,
    ) {
        CanvasDrawScope().draw(
            density = bitmapDensity,
            layoutDirection = LayoutDirection.Ltr,
            canvas = canvas,
            size = Size(width.toFloat(), height.toFloat()),
            block = {
                // 位图自复用池取出，先清空上一张的内容再绘制
                drawRect(color = Color.Black, blendMode = BlendMode.Clear)
                block()
            },
        )
    }
}
