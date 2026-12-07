package com.xzyht.notifyrelay.port.file

import android.content.Context
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.xzyht.notifyrelay.feature.notification.superisland.cache.SuperIslandImageStore
import com.xzyht.notifyrelay.shared.platform.port.system.ImageDecodePort
import com.xzyht.notifyrelay.ui.pages.superisland.SuperIslandImageCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 以 `SuperIslandImageStore` 与 [SuperIslandImageCache] 实现 [ImageDecodePort]。
 *
 * 缓存保存的是**降采样后**的位图：解码结果先按长边上限缩放再入缓存，
 * 交给界面的也是这一份，避免整张大图停留在组合状态里。
 */
class AndroidImageDecodePort(
    private val context: Context,
) : ImageDecodePort {
    override fun cached(data: String): ImageBitmap? = SuperIslandImageCache.get(data)?.asImageBitmap()

    override fun putCache(
        data: String,
        bitmap: ImageBitmap,
    ) {
        SuperIslandImageCache.put(data, bitmap.asAndroidBitmap())
    }

    override suspend fun decode(data: String): ImageBitmap? =
        withContext(Dispatchers.IO) {
            val decoded =
                SuperIslandImageStore
                    .decodeBitmap(context, data)
                    ?: return@withContext null
            // 入缓存时统一降采样，返回缓存中的那一份，使界面与缓存引用同一张位图
            SuperIslandImageCache.put(data, decoded).takeIf { !it.isRecycled }?.asImageBitmap()
        }
}
