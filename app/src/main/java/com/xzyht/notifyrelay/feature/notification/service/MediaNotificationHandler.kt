package com.xzyht.notifyrelay.feature.notification.service

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.PlaybackState
import android.service.notification.StatusBarNotification
import android.util.Base64
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.util.AppListHelper
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DeviceMessagePort
import com.xzyht.notifyrelay.feature.device.service.DeviceConnectionManagerSingleton
import com.xzyht.notifyrelay.feature.media.sample.PlaybackStatePosition
import com.xzyht.notifyrelay.feature.media.service.MediaSessionMonitorService
import com.xzyht.notifyrelay.feature.notification.superisland.media.MediaCapsulePresenter
import com.xzyht.notifyrelay.feature.notification.superisland.replica.FloatingReplicaManager
import com.xzyht.notifyrelay.feature.sync.MediaMessageBuilder
import com.xzyht.notifyrelay.superislandui.island.model.component.MediaProgress
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * 媒体播放通知处理器。
 *
 * 持有 MediaSession 数据缓存（由 `MediaSessionMonitorService` 经
 * [NotifyRelayNotificationListenerService.Companion.onMediaSessionUpdated] 回填），
 * 并负责把媒体通知转换为媒体播放状态包发送给远端。
 *
 * 缓存同时被静态回调入口与服务实例方法读取，因此本处理器为 object 单例，
 * 保证二者访问**同一个**实例。静态入口仍保留在
 * [NotifyRelayNotificationListenerService] 上（签名与可见性不可变），由它转发到此。
 *
 * 可见性为 public：`getMediaSessionData` 被服务的 public 静态方法转发，
 * 返回类型不能是 internal。
 */
object MediaNotificationHandler {
    private const val TAG = "NotifyRelayNotificationListenerService"

    // 媒体会话数据缓存
    private val mediaSessionDataCache = ConcurrentHashMap<String, MediaSessionData>()

    /** 最新的媒体播放通知（用于被外部工具查询并触发其 action）；媒体通知被移除且键匹配时清空。 */
    @Volatile
    var latestMediaSbn: StatusBarNotification? = null

    // 接收来自 MediaSessionMonitorService 的媒体会话数据
    fun onMediaSessionUpdated(
        packageName: String,
        title: String,
        artist: String,
        duration: Long,
        artBitmap: Any?,
        position: Long = -1L,
        isPlaying: Boolean = false,
        songKey: String? = null,
    ) {
        // 本应用自己的媒体会话（接收端发布到系统媒体中心）不再作为外部媒体转发。
        val service = NotifyRelayNotificationListenerService.instance ?: return
        if (packageName == service.applicationContext.packageName) return
        Logger.i(TAG, "Received MediaSession update: $packageName - $title")

        // 缓存媒体会话数据
        val mediaSessionData =
            MediaSessionData(
                packageName = packageName,
                title = title,
                artist = artist,
                duration = duration,
                artBitmap = artBitmap as? Bitmap,
                timestamp = System.currentTimeMillis(),
                position = position,
                isPlaying = isPlaying,
                songKey = songKey,
            )
        mediaSessionDataCache[packageName] = mediaSessionData

        // 立即处理媒体会话数据，确保歌词获取与通知获取同步
        // 查找对应的媒体通知并处理
        val activeNotifications = service.activeNotifications
        if (activeNotifications != null) {
            for (sbn in activeNotifications) {
                if (sbn.packageName == packageName && sbn.notification.category == Notification.CATEGORY_TRANSPORT) {
                    processMediaNotification(service.applicationContext, { DeviceConnectionManagerSingleton.getDeviceMessage(service.applicationContext) }, sbn)
                    break
                }
            }
        }
    }

    // 获取指定包名的媒体会话数据
    fun getMediaSessionData(packageName: String): MediaSessionData? = mediaSessionDataCache[packageName]

    /**
     * 本机 MediaSession 销毁时，关闭对应 packageName 的胶囊歌词浮窗。
     *
     * 通过 packageName 查找 CATEGORY_TRANSPORT 通知的 sbnKey，再 dismissBySource。
     * 若通知已被移除，[NotifyRelayNotificationListenerService.onNotificationRemoved] 应已先行关闭，
     * 此处找不到活动通知即视为已关闭，无需重复处理。
     */
    fun dismissCapsuleByPackageName(packageName: String) {
        val service = NotifyRelayNotificationListenerService.instance ?: return
        val activeNotifications = service.activeNotifications ?: return
        for (sbn in activeNotifications) {
            if (sbn.packageName == packageName && sbn.notification.category == Notification.CATEGORY_TRANSPORT) {
                val sbnKey = NotificationListenerProcessor.notificationKey(sbn)
                FloatingReplicaManager.dismissBySource(sbnKey)
                Logger.i(TAG, "MediaSession 销毁，关闭胶囊歌词浮窗: pkg=$packageName, sbnKey=$sbnKey")
                return
            }
        }
        Logger.d(TAG, "MediaSession 销毁，未找到对应媒体通知（可能已移除）: pkg=$packageName")
    }

    /**
     * 处理媒体播放通知
     */
    fun processMediaNotification(
        context: Context,
        deviceManagerProvider: () -> DeviceMessagePort,
        sbn: StatusBarNotification,
    ) {
        if (sbn.packageName == context.packageName) return
        val sbnKey = NotificationListenerProcessor.notificationKey(sbn)
        // 更新全局持有的最新媒体通知，方便外部通过工具类触发操作
        try {
            latestMediaSbn = sbn
        } catch (_: Exception) {
        }

        // 初始化变量
        var finalTitle: String
        var finalText: String
        var finalCoverUrl: String? = null

        // 使用 MediaSession 机制获取数据
        val mediaSessionData = getMediaSessionData(sbn.packageName)
        if (mediaSessionData != null) {
            Logger.i(TAG, "Using MediaSession data for ${sbn.packageName}")
            // 使用 MediaSession 数据
            finalTitle = mediaSessionData.title
            finalText = mediaSessionData.artist

            // 从 MediaSession 获取封面
            if (mediaSessionData.artBitmap != null) {
                try {
                    val stream = ByteArrayOutputStream()
                    mediaSessionData.artBitmap.compress(Bitmap.CompressFormat.JPEG, 80, stream)
                    val bytes = stream.toByteArray()
                    val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    finalCoverUrl = "data:image/jpeg;base64,$base64"
                } catch (e: Exception) {
                    Logger.e(TAG, "获取 MediaSession 封面失败", e)
                }
            }
        } else {
            // 没有 MediaSession 数据，跳过处理
            Logger.d(TAG, "No MediaSession data for ${sbn.packageName}, skipping media notification")
            return
        }

        // 检查胶囊歌词开关状态
        val capsuleLyricsEnabled = NotificationListenerProcessor.getStorageBoolean("capsule_lyrics_enabled", false)

        // 如果胶囊歌词开关开启，直接在本机内生成浮窗和通知
        if (capsuleLyricsEnabled) {
            try {
                Logger.i(TAG, "胶囊歌词开关开启，在本机内生成浮窗和通知: title='$finalTitle', text='$finalText'")

                val picMap = mutableMapOf<String, String>()
                if (!finalCoverUrl.isNullOrBlank()) {
                    picMap["miui.focus.pic_cover"] = finalCoverUrl
                    picMap["miui.focus.pic_app_icon"] = finalCoverUrl
                }

                val appName = AppListHelper.getApplicationLabel(context.applicationContext, sbn.packageName)
                MediaCapsulePresenter.show(
                    context = context.applicationContext,
                    sourceId = sbnKey,
                    title = finalTitle,
                    text = finalText,
                    appName = appName,
                    picMap = picMap,
                    mediaProgress = localMediaProgress(mediaSessionData),
                )
            } catch (e: Exception) {
                Logger.e(TAG, "在本机内生成浮窗和通知失败", e)
            }
        }

        if (!NotificationListenerProcessor.getStorageBoolean("send_media_notifications_enabled", true)) return

        try {
            val appName = AppListHelper.getApplicationLabel(context.applicationContext, sbn.packageName)
            // 进度与播放态在推送时刻现取：缓存里的位置停在元数据回调那一刻，
            // 用它配推送时刻会让接收端每轮把进度重置回旧位置。
            val controller = MediaSessionMonitorService.instance?.getPrimaryController()
            val live = controller?.takeIf { it.packageName == sbn.packageName }
            val livePlayback = live?.playbackState
            val livePosition =
                PlaybackStatePosition
                    .estimate(livePlayback, System.currentTimeMillis())
                    .takeIf { it >= 0L } ?: mediaSessionData.position
            // 控制器取不到时退回缓存判断，避免把未知当成暂停
            val livePlaying =
                if (live != null) livePlayback?.state == PlaybackState.STATE_PLAYING else mediaSessionData.isPlaying
            val liveDuration =
                live
                    ?.metadata
                    ?.getLong(MediaMetadata.METADATA_KEY_DURATION)
                    ?.takeIf { it > 0L } ?: mediaSessionData.duration
            MediaMessageBuilder.sendMediaPlayNotification(
                context.applicationContext,
                sbn.packageName,
                appName,
                finalTitle,
                finalText,
                finalCoverUrl,
                sbn.postTime,
                deviceManagerProvider(),
                isPlaying = livePlaying,
                positionMs = livePosition,
                durationMs = liveDuration,
                songKey = mediaSessionData.songKey,
            )
        } catch (e: Exception) {
            Logger.e(TAG, "发送媒体播放消息失败", e)
        }
    }

    /**
     * 本机会话的进度载荷；位置未知或无总时长时返回 null。
     *
     * 采样时刻取元数据采样时的系统时间：处理通知发生在采样之后，
     * 若改用当前时刻会把这段延迟算进已播时长。
     */
    private fun localMediaProgress(mediaSessionData: MediaSessionData): MediaProgress? {
        if (mediaSessionData.position < 0L || mediaSessionData.duration <= 0L) return null
        return MediaProgress(
            positionMs = mediaSessionData.position,
            durationMs = mediaSessionData.duration,
            isPlaying = mediaSessionData.isPlaying,
            sampledAtMs = mediaSessionData.timestamp,
        )
    }

    // 媒体会话数据类
    data class MediaSessionData(
        val packageName: String,
        val title: String,
        val artist: String,
        val duration: Long,
        val artBitmap: Bitmap?,
        val timestamp: Long,
        /** 采样时的播放位置（毫秒）；未知为 -1。 */
        val position: Long = -1L,
        /** 采样时的播放态。 */
        val isPlaying: Boolean = false,
        /** 公共识别器给出的歌曲身份：歌词滚动期间保持不变，供对端判定换曲。 */
        val songKey: String? = null,
    )
}
