package com.xzyht.notifyrelay.feature.notification.service

import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.IBinder
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.util.PermissionHelper
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DeviceDiscoveryPort
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DeviceMessagePort
import com.xzyht.notifyrelay.feature.device.service.DeviceConnectionManagerSingleton
import com.xzyht.notifyrelay.feature.media.service.MediaSessionMonitorService
import com.xzyht.notifyrelay.feature.notification.NotificationRepository
import com.xzyht.notifyrelay.feature.notification.superisland.replica.FloatingReplicaManager
import com.xzyht.notifyrelay.ui.activity.GuideActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * 系统通知监听服务：只承担系统回调、生命周期与媒体会话接线。
 *
 * 通知的过滤、去重、超级岛/普通转发、历史落库与移除收尾委托 [NotificationListenerProcessor]；
 * 媒体通知处理委托 [MediaNotificationHandler]；前台常驻通知与 WakeLock 委托 [ListenerForegroundController]。
 */
class NotifyRelayNotificationListenerService : NotificationListenerService() {
    companion object {
        private const val TAG = "NotifyRelayNotificationListenerService"

        /** 服务实例，供媒体处理器读取当前活跃通知、供开发者工具查询。 */
        @Volatile
        var instance: NotifyRelayNotificationListenerService? = null

        // 接收来自 MediaSessionMonitorService 的媒体会话数据
        @JvmStatic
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
            MediaNotificationHandler.onMediaSessionUpdated(packageName, title, artist, duration, artBitmap, position, isPlaying, songKey)
        }

        // 获取指定包名的媒体会话数据
        fun getMediaSessionData(packageName: String): MediaNotificationHandler.MediaSessionData? = MediaNotificationHandler.getMediaSessionData(packageName)

        // MediaSession 销毁时，关闭对应 packageName 的胶囊歌词浮窗
        fun dismissMediaCapsuleByPackageName(packageName: String) {
            MediaNotificationHandler.dismissCapsuleByPackageName(packageName)
        }

        /** 通知稳定键：优先使用系统 `sbn.key`，缺失时按 id、分隔符与包名拼接。 */
        internal fun notificationKey(
            sbn: StatusBarNotification,
            separator: String = "|",
        ): String = NotificationListenerProcessor.notificationKey(sbn, separator)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName == applicationContext.packageName &&
            sbn.notification.channelId == foregroundController.channelId &&
            sbn.id == foregroundController.notifyId
        ) {
            // 只补发本应用的前台服务通知（必须 channelId 和 id 都匹配）
            Logger.w(TAG, "前台服务通知被移除，自动补发！")
            startForegroundService()
        } else if (sbn.packageName == applicationContext.packageName) {
            if (sbn.notification.channelId == "super_island_replica") {
                // 超级岛相关通知被移除，关闭对应的浮窗条目
                Logger.i(TAG, "超级岛相关通知被移除，关闭对应的浮窗条目: id=${sbn.id}, channelId=${sbn.notification.channelId}")
                FloatingReplicaManager.closeByNotificationId(sbn.id)
            }
        } else {
            processor.onNotificationRemoved(sbn)
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        Logger.i(TAG, "[NotifyListener] onTaskRemoved called, rootIntent=$rootIntent")
        super.onTaskRemoved(rootIntent)
        // 重新启动服务，防止被系统杀死
        val restartIntent =
            Intent(applicationContext, NotifyRelayNotificationListenerService::class.java)
        applicationContext.startForegroundService(restartIntent)
    }

    override fun onCreate() {
        Logger.i(TAG, "[NotifyListener] onCreate called")
        instance = this
        processor = NotificationListenerProcessor(this) { deviceManager }
        processor.registerCacheCleaner()
        // 确保本地历史缓存已加载，避免首次拉取时判重失效
        NotificationRepository.init(applicationContext)
        // 初始化设备连接管理器并启动发现
        connectionManager = DeviceConnectionManagerSingleton.getDeviceDiscovery(applicationContext)
        foregroundController =
            ListenerForegroundController(applicationContext, connectionManager) { id, notification ->
                startForeground(id, notification)
            }
        try {
            connectionManager.startDiscovery()
        } catch (e: Exception) {
            Logger.w(TAG, "[NotifyListener] 启动设备发现失败", e)
        }

        mediaSessionMonitorService = MediaSessionMonitorService(this)
        mediaSessionMonitorService.initialize()

        // 监听设备状态变化，更新通知
        CoroutineScope(Dispatchers.Default).launch {
            try {
                connectionManager.devices.collect {
                    updateNotification()
                }
            } catch (e: Exception) {
                Logger.e(TAG, "设备状态监听协程异常退出，通知将不再自动更新", e)
            }
        }

        // 监听网络状态变化，更新通知
        val connectivityManager = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        networkCallback =
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    updateNotification()
                }

                override fun onLost(network: Network) {
                    updateNotification()
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities,
                ) {
                    updateNotification()
                }
            }
        connectivityManager.registerDefaultNetworkCallback(networkCallback!!)

        super.onCreate()
    }

    override fun onBind(intent: Intent?): IBinder? {
        Logger.i(TAG, "[NotifyListener] onBind called, intent=$intent")
        return super.onBind(intent)
    }

    private var foregroundJob: Job? = null

    // 前台常驻通知与 WakeLock 控制器
    private lateinit var foregroundController: ListenerForegroundController

    // 设备连接管理器
    private lateinit var connectionManager: DeviceDiscoveryPort
    internal val deviceManager: DeviceMessagePort by lazy { DeviceConnectionManagerSingleton.getDeviceMessage(applicationContext) }

    // 网络监听器
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    // 通知处理流水线
    private lateinit var processor: NotificationListenerProcessor

    // MediaSession 监控服务实例
    private lateinit var mediaSessionMonitorService: MediaSessionMonitorService

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        Logger.i(TAG, "[NotifyListener] onNotificationPosted called, sbnKey=${sbn.key}, pkg=${sbn.packageName}")
        processor.processNotification(sbn)
    }

    override fun onListenerConnected() {
        Logger.i(TAG, "[NotifyListener] onListenerConnected called")
        super.onListenerConnected()
        // 检查监听服务是否启用（复用 :base 的 ComponentName 精确匹配实现）
        val isEnabled = PermissionHelper.checkNotificationListenerServiceCanStart(applicationContext)
        Logger.i(TAG, "[NotifyListener] Listener enabled: $isEnabled")
        if (!isEnabled) {
            Logger.w(TAG, "[NotifyListener] NotificationListenerService 未被系统启用，无法获取通知！")
        }
        mediaSessionMonitorService.startMonitoring()
        // 启动时同步所有活跃通知到历史，后台处理
        val actives = activeNotifications
        if (actives != null) {
            Logger.i(TAG, "[NotifyListener] onListenerConnected: activeNotifications.size=${actives.size}")
            processor.syncActiveNotifications(actives)
        } else {
            Logger.w(TAG, "[NotifyListener] activeNotifications is null")
        }
        // 启动前台服务，保证后台存活
        startForegroundService()
        // 定时拉取活跃通知，保证后台实时性
        foregroundJob?.cancel()
        foregroundJob = processor.startPeriodicActiveSync { activeNotifications }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        // 释放 WakeLock（避免权限掉落时持有唤醒锁导致耗电）
        releaseWakeLock()
        mediaSessionMonitorService.stopMonitoring()

        // 兜底：通知监听权限被系统收回时，若应用仍处于前台，回弹引导页要求重新授权，
        // 避免胶囊歌词/媒体浮窗/转发等功能在权限掉落后静默失效且无入口恢复。
        if (PermissionHelper.isAppInForeground() &&
            !PermissionHelper.checkNotificationListenerServiceCanStart(this)
        ) {
            Logger.w(TAG, "[NotifyListener] 权限掉落且应用在前台，回弹引导页重新授权")
            try {
                val intent = Intent(this, GuideActivity::class.java)
                intent.putExtra("reauth", true)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                startActivity(intent)
            } catch (_: Exception) {
            }
        }
    }

    override fun onDestroy() {
        Logger.i(TAG, "[NotifyListener] onDestroy called")
        // 释放 Wake Lock
        releaseWakeLock()
        // 停止超级岛文案轮换并注销前台通知刷新入口
        if (this::foregroundController.isInitialized) {
            foregroundController.dispose()
        }
        instance = null
        super.onDestroy()
        foregroundJob?.cancel()
        if (this::processor.isInitialized) {
            processor.cancel()
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        mediaSessionMonitorService.stopMonitoring()
        mediaSessionMonitorService.destroy()
        // 停止设备连接
        try {
            if (this::connectionManager.isInitialized) {
                try {
                    connectionManager.stopDiscovery()
                } catch (e: Exception) {
                    Logger.w(TAG, "[NotifyListener] 停止设备发现失败", e)
                }
            }
        } catch (_: Exception) {
        }
        // 注销网络监听器
        try {
            val connectivityManager = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
            networkCallback?.let { connectivityManager.unregisterNetworkCallback(it) }
            networkCallback = null
        } catch (_: Exception) {
        }
    }

    private fun startForegroundService() {
        foregroundController.startForegroundService()
    }

    private fun releaseWakeLock() {
        if (this::foregroundController.isInitialized) {
            foregroundController.releaseWakeLock()
        }
    }

    private fun updateNotification() {
        foregroundController.updateNotification()
    }
}
