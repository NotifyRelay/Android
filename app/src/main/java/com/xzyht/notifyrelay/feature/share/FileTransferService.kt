package com.xzyht.notifyrelay.feature.share

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.xzyht.notifyrelay.ui.activity.MainActivity
import notifyrelay.shared.ui.port.TransferItem
import notifyrelay.shared.ui.port.TransferState

/**
 * 文件通道的前台服务。
 *
 * 传输状态由通知承担：进行中显示进度与取消动作，完成后显示落盘路径与「打开传输页」。
 * 首个传输开始时启动，全部结束后自行停止。
 */
class FileTransferService : Service() {
    companion object {
        private const val TAG = "FileTransfer"
        private const val CHANNEL_ID = "file_transfer"
        private const val NOTIFICATION_ID = 0x4F1
        private const val EXTRA_NAVIGATE = "navigate"
        const val NAVIGATE_FILE_TRANSFERS = "file_transfers"

        /** 通知上「取消」动作的 intent action。 */
        private const val ACTION_CANCEL = "cancel_transfer"
        private const val EXTRA_XID = "xid"

        /** 启动前台服务；已在前台时无副作用。 */
        fun start(context: Context) {
            val intent = Intent(context, FileTransferService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        /** 结束前台服务。 */
        fun stop(context: Context) {
            context.stopService(Intent(context, FileTransferService::class.java))
        }

        /** 当前实例；服务未启动时为 null。 */
        @Volatile
        private var instance: FileTransferService? = null

        /** 服务启动前收到的最后一条状态：`onCreate` 首次渲染时使用，避免第一条进度丢失。 */
        @Volatile
        private var pendingItem: TransferItem? = null

        /** 推送一次状态：服务未启动时先登记再启动，首条通知即为真实进度。 */
        fun publish(
            context: Context,
            item: TransferItem?,
        ) {
            pendingItem = item
            if (item == null) {
                instance?.update(null)
                return
            }
            val running = instance
            if (running != null) {
                running.update(item)
                return
            }
            start(context)
        }
    }

    private var current: TransferItem? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        ensureChannel()
        val initial = pendingItem
        current = initial
        startForeground(NOTIFICATION_ID, buildNotification(initial))
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        // 通知上的「取消」动作：转发给 core 的文件通道
        if (intent?.action == ACTION_CANCEL) {
            val xid = intent.getLongExtra(EXTRA_XID, 0L).toUInt()
            if (xid != 0u) {
                com.xzyht.notifyrelay.nativecore.NativeCore
                    .fileCancel(xid)
            }
        }
        return START_STICKY
    }

    /** 更新通知内容；全部结束时停止服务。 */
    fun update(item: TransferItem?) {
        current = item
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (item == null) {
            manager.cancel(NOTIFICATION_ID)
            stopSelf()
            return
        }
        manager.notify(NOTIFICATION_ID, buildNotification(item))
        if (item.state == TransferState.COMPLETED || item.state == TransferState.FAILED) {
            stopSelf()
        }
    }

    private fun ensureChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                "文件传输",
                NotificationManager.IMPORTANCE_LOW,
            )
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(item: TransferItem?): Notification {
        val openIntent =
            Intent(this, MainActivity::class.java).apply {
                putExtra(EXTRA_NAVIGATE, NAVIGATE_FILE_TRANSFERS)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        val contentIntent =
            PendingIntent.getActivity(
                this,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val builder =
            NotificationCompat
                .Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentIntent(contentIntent)
                .setOngoing(item?.state == TransferState.RUNNING)
                .setOnlyAlertOnce(true)
        if (item == null) {
            builder.setContentTitle("文件传输").setContentText("准备中")
        } else {
            builder.setContentTitle(item.fileName.ifEmpty { "文件传输" })
            builder.setContentText(describe(item))
            if (item.total > 0) {
                val progress = ((item.done * 100) / item.total).toInt().coerceIn(0, 100)
                builder.setProgress(100, progress, false)
            }
            if (item.state == TransferState.RUNNING || item.state == TransferState.PENDING) {
                val cancelIntent =
                    Intent(this, FileTransferService::class.java)
                        .setAction(ACTION_CANCEL)
                        .putExtra(EXTRA_XID, item.xid.toLong())
                val flags =
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                builder.addAction(
                    0,
                    "取消",
                    PendingIntent.getService(this, 1, cancelIntent, flags),
                )
            }
        }
        return builder.build()
    }

    private fun describe(item: TransferItem): String =
        when (item.state) {
            TransferState.PENDING -> item.peerName + " 等待接收"
            TransferState.RUNNING -> item.peerName + " 传输中"
            TransferState.COMPLETED -> item.peerName + " 已完成"
            TransferState.FAILED -> item.peerName + " 失败：" + (item.errorCode ?: "未知")
        }
}
