package com.xzyht.notifyrelay.feature.notification.superisland.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context

/**
 * Live Updates 通知渠道与发布通道的持有者。
 *
 * 渠道在构造时按 API 36（BAKLAVA）及以上的发布前提创建；发布与撤回只做系统调用，
 * 通知内容、样式与图标加载由调用方构建。
 */
internal class LiveUpdatesNotificationChannel(
    private val context: Context,
) {
    /** 系统通知服务；资格检查通过反射查询其提升通知能力。 */
    val notificationManager: NotificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    /** 创建或更新渠道；与系统 API 的幂等行为一致。 */
    fun createChannel() {
        val channel =
            NotificationChannel(
                LiveUpdatesNotificationText.CHANNEL_ID,
                LiveUpdatesNotificationText.CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH,
            )
        notificationManager.createNotificationChannel(channel)
    }
}
