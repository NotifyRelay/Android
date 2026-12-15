package com.xzyht.notifyrelay.feature.notification.superisland.notification

import android.content.Context
import android.graphics.Bitmap
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.util.image.ImageUtils

/**
 * 复刻通知的位图下载与相册图选取。
 *
 * 远程 URL、data URL 与本地资源都经 [ImageUtils.loadBitmap] 解码；
 * 下载或解码失败返回 null 并记录日志，不抛出。
 */
internal object ReplicaIconBitmapLoader {
    private const val TAG = "超级岛通知生成"

    /** 下载并解码位图；失败返回 null。 */
    suspend fun downloadBitmap(
        context: Context,
        url: String,
    ): Bitmap? =
        try {
            ImageUtils.loadBitmap(context, url)
        } catch (e: Exception) {
            Logger.w(TAG, "超级岛 下载图片失败: ${e.message}")
            null
        }

    /** 小图标兜底：仅当 picMap 含非空白 `miui.focus.pic_app_icon` 时下载应用图标。 */
    suspend fun downloadAppIconBitmapOrNull(
        context: Context,
        picMap: Map<String, String>?,
    ): Bitmap? {
        val appIconKey = "miui.focus.pic_app_icon"
        if (picMap.isNullOrEmpty() || !picMap.containsKey(appIconKey)) return null
        val appIconUrl = picMap[appIconKey]
        if (appIconUrl.isNullOrBlank()) return null
        return downloadBitmap(context, appIconUrl)
    }

    /** 加载专辑图位图，仅在文本长度 ≤ 6 且 picMap 含非空白 `miui.focus.pic_cover` 时执行。 */
    suspend fun loadAlbumBitmapOrNull(
        context: Context,
        picMap: Map<String, String>?,
        textLength: Int,
    ): Bitmap? {
        if (textLength > 6) return null
        val coverKey = "miui.focus.pic_cover"
        if (picMap.isNullOrEmpty() || !picMap.containsKey(coverKey)) return null
        val coverUrl = picMap[coverKey] ?: return null
        if (coverUrl.isBlank()) return null
        return downloadBitmap(context, coverUrl)
    }
}
