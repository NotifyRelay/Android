package com.xzyht.notifyrelay.feature.media.audio

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.feature.notification.NotificationChannels
import com.xzyht.notifyrelay.feature.notification.superisland.formatter.LocalNotificationAction
import com.xzyht.notifyrelay.feature.notification.superisland.formatter.SuperIslandLocalNotificationInjector

/** MiPlay 音频会话前台服务。 */
class MiPlayAudioForegroundService : Service() {
    override fun onCreate() {
        super.onCreate()
        NotificationChannels.ensure(this, CHANNEL_ID, "MiPlay 音频", NotificationManager.IMPORTANCE_LOW) {
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        val deviceName = intent?.getStringExtra(EXTRA_DEVICE_NAME) ?: "局域网设备"
        val direction = intent?.getStringExtra(EXTRA_DIRECTION) ?: "recv"
        val title = if (direction == "send") "正在投送音频" else "正在接收局域网音频"
        val text = if (direction == "send") "正在向 $deviceName 投送音频" else "正在接收来自局域网的音频"
        val stopIntent =
            Intent(STOP_ACTION).apply {
                setPackage(packageName)
                addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            }
        val pendingIntent =
            PendingIntent.getBroadcast(
                this,
                0,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val builder =
            NotificationCompat
                .Builder(this, CHANNEL_ID)
                .setContentTitle(title)
                .setContentText(text)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setOngoing(true)
                .setShowWhen(false)
        SuperIslandLocalNotificationInjector.writeLocalSpecInjection(
            builder = builder,
            context = this,
            title = title,
            text = text,
            action =
                LocalNotificationAction(
                    iconRes = android.R.drawable.ic_media_pause,
                    title = "停止",
                    pendingIntent = pendingIntent,
                ),
        )
        val foregroundType =
            if (direction == "send") {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            }
        try {
            ServiceCompat.startForeground(this, NOTIFY_ID, builder.build(), foregroundType)
        } catch (error: Exception) {
            Logger.e(TAG, "MiPlay 前台服务进入前台失败: direction=$direction type=$foregroundType", error)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
    }

    companion object {
        private const val TAG = "MiPlayAudioService"
        private const val CHANNEL_ID = NotificationChannels.AUDIO_RELAY
        private const val NOTIFY_ID = 1003
        const val STOP_ACTION = "com.xzyht.notifyrelay.STOP_MIPLAY_AUDIO"
        const val EXTRA_DEVICE_NAME = "device_name"
        const val EXTRA_DIRECTION = "direction"

        fun start(
            context: Context,
            deviceName: String,
            direction: String,
        ) {
            val intent =
                Intent(context, MiPlayAudioForegroundService::class.java).apply {
                    putExtra(EXTRA_DEVICE_NAME, deviceName)
                    putExtra(EXTRA_DIRECTION, direction)
                }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, MiPlayAudioForegroundService::class.java))
        }
    }
}
