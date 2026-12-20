package com.xzyht.notifyrelay.ui.pages.superisland

import android.graphics.Bitmap
import com.xzyht.notifyrelay.base.util.image.ImageUtils
import com.xzyht.notifyrelay.shared.ui.pages.superisland.SUPER_ISLAND_IMAGE_MAX_DIMENSION
import kotlin.math.max

/**
 * 超级岛图片的位图缓存（按内容键）。
 *
 * **不回收位图**：缓存只是弱持有，条目被淘汰后位图由 GC 回收。Compose 持有的是同一批位图对象，
 * 在这里主动 `recycle()` 会让仍在绘制的帧命中已回收位图并崩溃（`Canvas: trying to use a recycled bitmap`）。
 * 因此淘汰只移除映射，不释放底层像素。
 */
internal object SuperIslandImageCache {
    /** 缓存条目上限；位图已按 [SUPER_ISLAND_IMAGE_MAX_DIMENSION] 降采样。 */
    private const val MAX_CACHE_SIZE = 32

    private val cache =
        object : LinkedHashMap<String, Bitmap>(MAX_CACHE_SIZE, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean = size > MAX_CACHE_SIZE
        }

    fun get(key: String): Bitmap? =
        synchronized(this) {
            val cached = cache[key]
            if (cached != null && cached.isRecycled) {
                cache.remove(key)
                return@synchronized null
            }
            cached
        }

    /**
     * 写入缓存并返回缓存中实际保存的位图。
     *
     * 超过长边上限时按上限降采样，原图交给 GC；**不在此回收**。
     */
    fun put(
        key: String,
        bitmap: Bitmap,
    ): Bitmap {
        if (bitmap.isRecycled) return bitmap
        val normalized = normalizeBitmap(bitmap)
        synchronized(this) {
            cache[key] = normalized
        }
        return normalized
    }

    /**
     * 清空缓存条目。
     *
     * 只移除映射，不回收 Bitmap 本体。
     */
    fun clear() {
        synchronized(this) {
            cache.clear()
        }
    }

    /** 按长边上限降采样；不回收入参。 */
    private fun normalizeBitmap(source: Bitmap): Bitmap {
        if (source.isRecycled) return source
        val width = source.width
        val height = source.height
        if (width <= 0 || height <= 0) return source

        var working = source
        if (max(width, height) > SUPER_ISLAND_IMAGE_MAX_DIMENSION) {
            working = ImageUtils.scaleDown(source, SUPER_ISLAND_IMAGE_MAX_DIMENSION)
        }
        if (working.config == Bitmap.Config.HARDWARE) {
            working.copy(Bitmap.Config.ARGB_8888, false)?.let { working = it }
        }
        return working
    }
}
