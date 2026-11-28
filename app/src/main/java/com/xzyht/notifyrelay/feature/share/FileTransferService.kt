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
import notifyrelay.shared.ui.port.TransferDirection
import notifyrelay.shared.ui.port.TransferItem
import notifyrelay.shared.ui.port.TransferState

/**
 * 文件通道的前台服务。
 *
 * 传输状态由通知承担：进行中显示进度与取消动作；结束时转入完结通知并常驻，
 * 直到用户点开或主动清除。完结通知的正文是落盘路径，点击用系统文件管理器打开所在目录。
 * 前台服务在传输结束时停止，完结通知不依赖服务存活。
 */
class FileTransferService : Service() {
    companion object {
        private const val TAG = "FileTransfer"
        private const val CHANNEL_ID = "file_transfer"
        private const val NOTIFICATION_ID = 0x4F1

        /** 完结通知 id：与前台通知分开，前台服务停止时不会连带清除。 */
        private const val DONE_NOTIFICATION_ID = 0x4F2

        /** 无 xid 的失败提示 id：与完结通知分开，两类提示不会互相覆盖。 */
        private const val FAILED_NOTIFICATION_ID = 0x4F3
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

        /**
         * 提示一次无法归到具体传输的失败。
         *
         * 事件没有 xid 时进不了传输列表，也没有前台服务可承载；只发一条可清除的通知。
         */
        fun failOnce(
            context: Context,
            reason: String,
        ) {
            val appContext = context.applicationContext
            val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(CHANNEL_ID, "文件传输", NotificationManager.IMPORTANCE_LOW)
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                manager.createNotificationChannel(channel)
            }
            val notification =
                NotificationCompat
                    .Builder(appContext, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle("文件传输失败")
                    .setContentText(reason)
                    .setAutoCancel(true)
                    .setOnlyAlertOnce(true)
                    .build()
            runCatching { manager.notify(FAILED_NOTIFICATION_ID, notification) }
                .onFailure {
                    notifyrelay.base.log.Logger
                        .w(TAG, "发送失败提示失败", it)
                }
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

    /** 更新通知内容；结束时转入完结通知并停止前台服务。 */
    fun update(item: TransferItem?) {
        current = item
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (item == null) {
            manager.cancel(NOTIFICATION_ID)
            stopSelf()
            return
        }
        if (item.state == TransferState.COMPLETED || item.state == TransferState.FAILED) {
            // 只有接收需要留下完结通知：用户要据此找到落盘文件。
            // 发送的结果界面里已有记录，再留一条通知只会堆噪
            if (item.direction == TransferDirection.INBOUND) {
                // 前台通知随服务停止会被系统收回，完结通知用独立 id 先发出去
                manager.notify(DONE_NOTIFICATION_ID, buildNotification(item))
            }
            manager.cancel(NOTIFICATION_ID)
            stopSelf()
            return
        }
        manager.notify(NOTIFICATION_ID, buildNotification(item))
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
        val running = item != null && !isFinished(item)
        val builder =
            NotificationCompat
                .Builder(this, CHANNEL_ID)
                .setSmallIcon(
                    if (item?.direction == TransferDirection.INBOUND) {
                        android.R.drawable.stat_sys_download_done
                    } else {
                        android.R.drawable.stat_sys_upload_done
                    },
                ).setContentIntent(contentIntentOf(item))
                .setOngoing(running)
                .setOnlyAlertOnce(true)
                // 完结通知可被用户清除；进行中的前台通知不可清除
                .setAutoCancel(!running)
        if (item == null) {
            builder.setContentTitle("文件传输").setContentText("准备中")
            return builder.build()
        }
        builder.setContentTitle(item.fileName.ifEmpty { "文件传输" })
        builder.setContentText(describe(item))
        if (running && item.total > 0) {
            val progress = ((item.done * 100) / item.total).toInt().coerceIn(0, 100)
            builder.setProgress(100, progress, false)
        }
        // 完结通知把落盘路径放进展开态：点开与展开都能确认文件落在哪
        if (!running) {
            val dir = landingPathOf(item)
            if (dir.isNotEmpty()) builder.setStyle(NotificationCompat.BigTextStyle().bigText(dir))
        }
        if (running) {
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
        return builder.build()
    }

    /** 传输是否已结束（成功或失败）。 */
    private fun isFinished(item: TransferItem): Boolean = item.state == TransferState.COMPLETED || item.state == TransferState.FAILED

    /**
     * 点击通知的去向。
     *
     * 接收完成后直接进 DocumentsUI 的目标目录，与「文件已保存」的语义一致；
     * 进行中的通知进入应用的文件传输页。
     */
    private fun contentIntentOf(item: TransferItem?): PendingIntent {
        val dir = item?.takeIf { isFinished(it) && it.direction == TransferDirection.INBOUND }?.let(::landingPathOf).orEmpty()
        val intent =
            if (dir.isNotEmpty()) {
                DownloadDirOpener.intentFor(this, dir)
                    ?: Intent(this, MainActivity::class.java).apply {
                        putExtra(EXTRA_NAVIGATE, NAVIGATE_FILE_TRANSFERS)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }
            } else {
                Intent(this, MainActivity::class.java).apply {
                    putExtra(EXTRA_NAVIGATE, NAVIGATE_FILE_TRANSFERS)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
            }
        return PendingIntent.getActivity(
            this,
            if (dir.isEmpty()) 0 else 2,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** 接收完成后通知与点击指向的目录：文件所在目录，缺失时退回落盘根目录。 */
    private fun landingPathOf(item: TransferItem): String {
        val file = item.path
        if (!file.isNullOrEmpty()) {
            java.io
                .File(file)
                .parentFile
                ?.absolutePath
                ?.let { return it }
        }
        return DownloadDirResolver.resolve(this).path
    }

    /** 通知正文：先写方向与对端，再写状态。 */
    private fun describe(item: TransferItem): String {
        val peer =
            when (item.direction) {
                TransferDirection.OUTBOUND -> "发送给 " + item.peerName
                TransferDirection.INBOUND -> "接收自 " + item.peerName
            }
        return when (item.state) {
            TransferState.PENDING -> peer + " 等待确认"
            TransferState.RUNNING -> peer + " 传输中"
            TransferState.COMPLETED -> peer + " 已完成，点击打开所在目录"
            TransferState.FAILED -> peer + " 失败：" + (item.errorCode ?: "未知")
        }
    }
}
