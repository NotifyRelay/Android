package com.xzyht.notifyrelay.feature.media.audio

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.domain.feature.media.MediaControlAction
import com.xzyht.notifyrelay.domain.feature.media.MediaSessionSnapshot
import com.xzyht.notifyrelay.domain.feature.media.MiPlayAudioPortRegistry
import com.xzyht.notifyrelay.domain.feature.media.MiPlayReceiverMediaSession
import com.xzyht.notifyrelay.feature.media.session.AndroidReceiverMediaSessionBridge
import com.xzyht.notifyrelay.feature.notification.NotificationChannels
import com.xzyht.notifyrelay.feature.notification.superisland.formatter.LocalNotificationAction
import com.xzyht.notifyrelay.feature.notification.superisland.formatter.SuperIslandLocalNotificationInjector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** MiPlay 音频会话前台服务；接收方向同时承载系统媒体会话。 */
class MiPlayAudioForegroundService : Service() {
    private var mediaSession: MediaSession? = null
    private var currentDirection: String = "recv"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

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
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> {
                control(MediaControlAction.PLAY_PAUSE)
                return START_NOT_STICKY
            }
            ACTION_PREVIOUS -> {
                control(MediaControlAction.PREVIOUS)
                return START_NOT_STICKY
            }
            ACTION_NEXT -> {
                control(MediaControlAction.NEXT)
                return START_NOT_STICKY
            }
        }
        val deviceName = intent?.getStringExtra(EXTRA_DEVICE_NAME) ?: "局域网设备"
        val direction = intent?.getStringExtra(EXTRA_DIRECTION) ?: "recv"
        currentDirection = direction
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
        if (direction == "recv") {
            ensureMediaSession()
            val snapshot = AndroidReceiverMediaSessionBridge.session.value
            if (snapshot != null) {
                builder
                    .setContentTitle(snapshot.title.orEmpty().ifBlank { title })
                    .setContentText(snapshot.artist.orEmpty().ifBlank { text })
                    .setLargeIcon(loadArtwork(snapshot.coverUrl))
                addMediaActions(builder, snapshot)
                publishMediaSession(snapshot)
            }
        }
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

    private fun actionIntent(
        action: String,
        requestCode: Int,
    ): PendingIntent =
        PendingIntent.getService(
            this,
            requestCode,
            Intent(this, MiPlayAudioForegroundService::class.java).apply {
                this.action = action
                putExtra(EXTRA_DIRECTION, currentDirection)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun ensureMediaSession() {
        if (mediaSession != null) return
        val session = MediaSession(this, "NotifyRelayMiPlayReceiver")
        session.setCallback(
            object : MediaSession.Callback() {
                override fun onPlay() {
                    control(MediaControlAction.PLAY_PAUSE)
                }

                override fun onPause() {
                    control(MediaControlAction.PLAY_PAUSE)
                }

                override fun onSkipToNext() {
                    control(MediaControlAction.NEXT)
                }

                override fun onSkipToPrevious() {
                    control(MediaControlAction.PREVIOUS)
                }

                override fun onStop() {
                    stopReceive()
                }
            },
            null,
        )
        session.isActive = true
        mediaSession = session
        scope.launch {
            AndroidReceiverMediaSessionBridge.session.collect { snapshot ->
                if (snapshot == null) {
                    session.isActive = false
                    return@collect
                }
                session.isActive = true
                publishMediaSession(snapshot)
                if (currentDirection == "recv") updateNotification(snapshot)
            }
        }
    }

    private fun control(action: MediaControlAction) {
        val port = MiPlayAudioPortRegistry.current ?: return
        val receiverAction = MiPlayReceiverMediaSession.toControlAction(port.snapshot(), action) ?: return
        port.control(receiverAction)
        port.refresh()
    }

    private fun stopReceive() {
        MiPlayAudioPortRegistry.current?.stopReceive()
        MiPlayAudioPortRegistry.current?.refresh()
    }

    private fun publishMediaSession(snapshot: MediaSessionSnapshot) {
        val session = mediaSession ?: return
        val metadata =
            MediaMetadata
                .Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, snapshot.title.orEmpty())
                .putString(MediaMetadata.METADATA_KEY_ARTIST, snapshot.artist.orEmpty())
                .putString(MediaMetadata.METADATA_KEY_ALBUM, snapshot.album.orEmpty())
                .putLong(MediaMetadata.METADATA_KEY_DURATION, snapshot.durationMs ?: 0L)
        loadArtwork(snapshot.coverUrl)?.let { metadata.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, it) }
        session.setMetadata(metadata.build())
        val position = snapshot.positionMs ?: 0L
        session.setPlaybackState(
            PlaybackState
                .Builder()
                .setState(
                    if (snapshot.isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    position,
                    1f,
                ).setActions(
                    PlaybackState.ACTION_PLAY or
                        PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or
                        PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackState.ACTION_STOP,
                ).build(),
        )
    }

    private fun updateNotification(snapshot: MediaSessionSnapshot) {
        val builder =
            NotificationCompat
                .Builder(this, CHANNEL_ID)
                .setContentTitle(snapshot.title.orEmpty().ifBlank { "正在接收局域网音频" })
                .setContentText(snapshot.artist.orEmpty())
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setLargeIcon(loadArtwork(snapshot.coverUrl))
                .setOngoing(true)
                .setShowWhen(false)
        addMediaActions(builder, snapshot)
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        runCatching { manager?.notify(NOTIFY_ID, builder.build()) }
    }

    private fun addMediaActions(
        builder: NotificationCompat.Builder,
        snapshot: MediaSessionSnapshot,
    ) {
        builder
            .addAction(
                android.R.drawable.ic_media_previous,
                "上一首",
                actionIntent(ACTION_PREVIOUS, REQUEST_PREVIOUS),
            ).addAction(
                if (snapshot.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (snapshot.isPlaying) "暂停" else "播放",
                actionIntent(ACTION_PLAY_PAUSE, REQUEST_PLAY_PAUSE),
            ).addAction(
                android.R.drawable.ic_media_next,
                "下一首",
                actionIntent(ACTION_NEXT, REQUEST_NEXT),
            )
    }

    private fun loadArtwork(url: String?): android.graphics.Bitmap? {
        val value = url?.takeIf { it.isNotBlank() } ?: return null
        return runCatching {
            if (value.startsWith("data:")) {
                val comma = value.indexOf(',')
                if (comma < 0) return@runCatching null
                val bytes = android.util.Base64.decode(value.substring(comma + 1), android.util.Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } else if (value.startsWith("http://") || value.startsWith("https://")) {
                val bytes =
                    java.net
                        .URL(value)
                        .openStream()
                        .use { it.readBytes() }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } else {
                BitmapFactory.decodeFile(value)
            }
        }.getOrNull()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        mediaSession?.let { session ->
            session.isActive = false
            session.release()
        }
        mediaSession = null
        super.onDestroy()
    }

    companion object {
        private const val TAG = "MiPlayAudioService"
        private const val CHANNEL_ID = NotificationChannels.AUDIO_RELAY
        private const val NOTIFY_ID = 1003
        const val STOP_ACTION = "com.xzyht.notifyrelay.STOP_MIPLAY_AUDIO"
        const val EXTRA_DEVICE_NAME = "device_name"
        const val EXTRA_DIRECTION = "direction"
        private const val ACTION_PLAY_PAUSE = "com.xzyht.notifyrelay.MIPLAY_PLAY_PAUSE"
        private const val ACTION_PREVIOUS = "com.xzyht.notifyrelay.MIPLAY_PREVIOUS"
        private const val ACTION_NEXT = "com.xzyht.notifyrelay.MIPLAY_NEXT"
        private const val REQUEST_PLAY_PAUSE = 1
        private const val REQUEST_PREVIOUS = 2
        private const val REQUEST_NEXT = 3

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
