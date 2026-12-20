package com.xzyht.notifyrelay.feature.notification.superisland.notification

import android.app.Notification
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.Icon
import androidx.core.graphics.createBitmap
import com.xzyht.notifyrelay.base.log.Logger

/**
 * 复刻通知小图标的反射注入与透明占位。
 *
 * 注入带缓存键时同时写入 [ReplicaIconCache]，供 [ReplicaScrollUpdater] 恢复；
 * 反射失败只记录日志并保留原图标。位图下载与相册图选取由 [ReplicaIconBitmapLoader] 负责，
 * 胶囊通知重建由 [ReplicaCapsuleNotificationBuilder] 负责。
 */
internal object ReplicaSmallIconWriter {
    private const val TAG = "超级岛通知生成"

    /** 将 mSmallIcon 替换为 1×1 透明位图，避免默认小图标抢占左岛图文组件。 */
    fun clearSmallIcon(notification: Notification) {
        try {
            val transparentIcon =
                Icon.createWithBitmap(
                    createBitmap(1, 1).apply { eraseColor(Color.TRANSPARENT) },
                )
            val field = Notification::class.java.getDeclaredField("mSmallIcon")
            field.isAccessible = true
            field.set(notification, transparentIcon)
        } catch (e: Exception) {
            Logger.w(TAG, "超级岛 清除小图标失败: ${e.message}")
        }
    }

    /** 把位图写入 mSmallIcon；cacheKey 非空时同时缓存供滚动更新复用。 */
    fun injectSmallIcon(
        notification: Notification,
        bitmap: Bitmap?,
        cacheKey: String? = null,
    ) {
        bitmap?.let {
            try {
                val icon = Icon.createWithBitmap(it)
                val field = Notification::class.java.getDeclaredField("mSmallIcon")
                field.isAccessible = true
                field.set(notification, icon)
                if (cacheKey != null) {
                    ReplicaIconCache.put(cacheKey, icon)
                }
            } catch (e: Exception) {
                Logger.w(TAG, "超级岛 注入小图标失败: ${e.message}")
            }
        }
    }
}
