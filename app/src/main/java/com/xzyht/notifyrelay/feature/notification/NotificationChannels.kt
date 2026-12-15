package com.xzyht.notifyrelay.feature.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context

/**
 * 应用通知渠道的统一入口。
 *
 * 集中声明渠道 id、名称与重要级别；创建逻辑按 id 幂等，已存在的渠道不重复创建。
 */
object NotificationChannels {
    const val AUDIO_RELAY = "audio_relay_fg"
    const val MEDIA_PROJECTION = "media_projection_fg"
    const val FILE_TRANSFER = "file_transfer"
    const val CLIPBOARD_OVERSIZE = "clipboard_oversize"
    const val REMOTE_NOTIFICATION = "notifyrelay_remote"
    const val TEMP_NOTIFICATION = "notifyrelay_temp"
    const val FOREGROUND_SERVICE = "notifyrelay_foreground"
    const val SUPER_ISLAND_REPLICA = "super_island_replica"

    /**
     * 确保指定渠道存在，不存在时用 [configure] 配置并创建。
     *
     * @param context 用于获取通知服务。
     * @param id 渠道 id。
     * @param name 渠道显示名。
     * @param importance 渠道重要级别。
     * @param configure 额外配置；默认不做。
     */
    fun ensure(
        context: Context,
        id: String,
        name: String,
        importance: Int,
        configure: NotificationChannel.() -> Unit = {},
    ) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(id) != null) return
        val channel = NotificationChannel(id, name, importance).apply(configure)
        manager.createNotificationChannel(channel)
    }
}
