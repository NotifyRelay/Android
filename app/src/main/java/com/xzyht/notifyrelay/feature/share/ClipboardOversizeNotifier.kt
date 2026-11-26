package com.xzyht.notifyrelay.feature.share

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import notifyrelay.base.log.Logger

/**
 * 超限剪贴板内容的待发送提示。
 *
 * 后台收到超过剪贴板通道阈值的内容时无法拉起选择界面，改发一条通知；
 * 点击后进入应用，由用户在剪贴板页触发同步并选择目标设备。
 */
object ClipboardOversizeNotifier {
    private const val TAG = "FileShare"
    private const val CHANNEL_ID = "clipboard_oversize"
    private const val NOTIFICATION_ID = 0x4F2

    /** 发出一条待发送提示；重复调用覆盖同一条通知。 */
    fun notifyOversize(context: Context) {
        val appContext = context.applicationContext
        val manager =
            appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "剪贴板待发送", NotificationManager.IMPORTANCE_DEFAULT),
            )
        }
        val openIntent =
            Intent(appContext, com.xzyht.notifyrelay.ui.activity.MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        val pending =
            PendingIntent.getActivity(
                appContext,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            NotificationCompat
                .Builder(appContext, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_notify_sync)
                .setContentTitle("剪贴板内容过大")
                .setContentText("点击选择设备后以文件发送")
                .setContentIntent(pending)
                .setAutoCancel(true)
                .build()
        runCatching { manager.notify(NOTIFICATION_ID, notification) }
            .onFailure { Logger.w(TAG, "发送待发送提示失败", it) }
    }
}
