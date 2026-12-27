package com.xzyht.notifyrelay.feature.media.service

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.feature.notification.NotificationChannels
import com.xzyht.notifyrelay.feature.notification.superisland.formatter.SuperIslandLocalNotificationInjector

class MediaProjectionForegroundService : Service() {
    private var foregroundStarted = false

    override fun onCreate() {
        super.onCreate()
        val channelId = NotificationChannels.MEDIA_PROJECTION
        NotificationChannels.ensure(this, channelId, "屏幕捕获", NotificationManager.IMPORTANCE_LOW) {
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
        }

        val title = "屏幕捕获"
        val text = "正在通过屏幕捕获获取音频…"
        val builder =
            NotificationCompat
                .Builder(this, channelId)
                .setContentTitle(title)
                .setContentText(text)
                .setSmallIcon(android.R.drawable.ic_menu_camera)
        // 按「设置 → 超级岛 → 规范信息注入方式」注入规范信息（超级岛 / Live Updates 二选一）
        SuperIslandLocalNotificationInjector.writeLocalSpecInjection(
            builder = builder,
            context = this,
            title = title,
            text = text,
        )
        try {
            startForeground(1002, builder.build())
            foregroundStarted = true
        } catch (error: Exception) {
            Logger.e(TAG, "屏幕捕获前台服务进入前台失败", error)
            stopSelf()
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        if (!foregroundStarted) return START_NOT_STICKY
        // onCreate 已完成 startForeground，此时服务已注册为 mediaProjection 前台服务，
        // 通知外部逻辑可以安全调用 getMediaProjection（Android 14+ 的硬性要求）
        markReady()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        synchronized(lock) {
            isForegroundReady = false
            callbackInvoked = false
            onForegroundReady = null
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "MediaProjectionService"
        private val lock = Any()

        @Volatile
        private var isForegroundReady = false

        @Volatile
        private var callbackInvoked = false

        var onForegroundReady: (() -> Unit)? = null
            set(value) {
                field = value
                synchronized(lock) {
                    if (value != null && isForegroundReady && !callbackInvoked) {
                        callbackInvoked = true
                        value.invoke()
                    }
                }
            }

        private fun markReady() {
            synchronized(lock) {
                isForegroundReady = true
                if (!callbackInvoked) {
                    callbackInvoked = true
                    onForegroundReady?.invoke()
                }
            }
        }

        fun stop(context: Context) {
            synchronized(lock) {
                isForegroundReady = false
                callbackInvoked = false
                onForegroundReady = null
            }
            context.stopService(Intent(context, MediaProjectionForegroundService::class.java))
        }
    }
}
