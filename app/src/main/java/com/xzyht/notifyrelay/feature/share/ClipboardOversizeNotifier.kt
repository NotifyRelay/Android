package com.xzyht.notifyrelay.feature.share

import android.R
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.shared.platform.port.file.ShareFile
import com.xzyht.notifyrelay.shared.platform.port.file.ShareKind
import com.xzyht.notifyrelay.ui.activity.MainActivity
import java.io.File

/**
 * 超限剪贴板内容的待发送提示。
 *
 * 后台收到超过剪贴板通道阈值的内容时无法拉起选择界面：内容先落成缓存文件并登记为待发送批次，
 * 再由本通知告知用户。点击通知进入应用，由主界面的目标选择弹窗完成发送。
 */
object ClipboardOversizeNotifier {
    private const val TAG = "FileShare"
    private const val CHANNEL_ID = "clipboard_oversize"

    /** 与 [FileTransferService] 的通知 id 分开：两类提示语义不同，共用一个 id 会互相覆盖。 */
    private const val NOTIFICATION_ID = 0x4F4

    /**
     * 把超限内容登记为待发送批次并发出一条提示。
     *
     * @param kind 内容来源，决定完成后是否回写剪贴板
     * @param file 已落盘的内容文件
     */
    fun notifyOversize(
        context: Context,
        kind: ShareKind,
        file: File,
    ) {
        val port = FileSharePortHolder.port
        if (port == null) {
            Logger.w(TAG, "文件通道端口未就绪，超限内容无法登记待发送")
            return
        }
        port.requestShare(
            kind,
            listOf(
                ShareFile(
                    displayName = file.name,
                    mimeType = if (kind == ShareKind.CLIPBOARD_IMAGE) "image/png" else "text/plain",
                    sourceRef = file.absolutePath,
                    sizeBytes = file.length(),
                ),
            ),
        )
        notifyPending(context)
    }

    /** 发出一条待发送提示；重复调用覆盖同一条通知。 */
    private fun notifyPending(context: Context) {
        val appContext = context.applicationContext
        val manager =
            appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "剪贴板待发送", NotificationManager.IMPORTANCE_DEFAULT),
            )
        }
        val openIntent =
            Intent(appContext, MainActivity::class.java).apply {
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
                .setSmallIcon(R.drawable.stat_notify_sync)
                .setContentTitle("剪贴板内容过大")
                .setContentText("点击选择设备后以文件发送")
                .setContentIntent(pending)
                .setAutoCancel(true)
                .build()
        runCatching { manager.notify(NOTIFICATION_ID, notification) }
            .onFailure { Logger.w(TAG, "发送待发送提示失败", it) }
    }
}
