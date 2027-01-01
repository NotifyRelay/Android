package com.xzyht.notifyrelay.feature.notification.service

import android.app.Notification
import android.content.Context
import android.database.sqlite.SQLiteException
import android.service.notification.StatusBarNotification
import com.xzyht.notifyrelay.base.SuperIslandStorageKeys
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.util.AppListHelper
import com.xzyht.notifyrelay.data.AppPreferences
import com.xzyht.notifyrelay.data.prefBoolean
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DeviceMessagePort
import com.xzyht.notifyrelay.feature.notification.NotificationRepository
import com.xzyht.notifyrelay.feature.notification.NotificationTextReader
import com.xzyht.notifyrelay.feature.notification.filter.BackendLocalFilter
import com.xzyht.notifyrelay.feature.notification.superisland.replica.FloatingReplicaManager
import com.xzyht.notifyrelay.feature.notification.superisland.store.LocalSuperIslandTracker
import com.xzyht.notifyrelay.feature.sync.MediaMessageBuilder
import com.xzyht.notifyrelay.feature.sync.MessageBuilder
import com.xzyht.notifyrelay.feature.sync.SuperIslandMessageBuilder
import com.xzyht.notifyrelay.superislandui.island.build.SuperIslandManager
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration.Companion.milliseconds

/**
 * 监听服务收到的本机通知处理流水线。
 *
 * 负责媒体通知分流、超级岛检测与串行转发、本地过滤与去重缓存、历史落库与普通通知转发、
 * 以及第三方通知移除后的收尾。通知监听服务只负责系统回调与生命周期，
 * 并把第三方通知的发布、移除和周期轮询委托给本类。
 */
internal class NotificationListenerProcessor(
    /** 宿主监听服务上下文：历史落库沿用服务上下文，其余系统调用使用其 applicationContext。 */
    private val context: Context,
    private val deviceManagerProvider: () -> DeviceMessagePort,
) {
    companion object {
        private const val TAG = "NotifyRelayNotificationListenerService"

        /** 通知稳定键：优先使用系统 `sbn.key`，缺失时按 id 与包名拼接。 */
        fun notificationKey(
            sbn: StatusBarNotification,
            separator: String = "|",
        ): String = sbn.key ?: (sbn.id.toString() + separator + sbn.packageName)

        /** 读取偏好布尔值；存储层读取失败时返回默认值。 */
        fun getStorageBoolean(
            key: String,
            defaultValue: Boolean,
        ): Boolean =
            try {
                AppPreferences.get(prefBoolean(key), defaultValue)
            } catch (_: Exception) {
                defaultValue
            }
    }

    private val deviceManager: DeviceMessagePort get() = deviceManagerProvider()

    // 已处理通知去重缓存；监听线程、轮询协程与缓存清理回调共用同一实例
    private val processedNotifications = NotificationProcessedCache()

    // 超级岛转发专用作用域：串行发送
    private val sendScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sendMutex = Mutex()

    /** 向历史仓库注册已处理缓存清理器；空集合表示清除全部缓存。 */
    fun registerCacheCleaner() {
        NotificationRepository.registerCacheCleaner { keysToRemove ->
            if (keysToRemove.isEmpty()) {
                processedNotifications.clear()
            } else {
                processedNotifications.removeAll(keysToRemove)
            }
        }
    }

    /** 停止超级岛转发协程，服务销毁时调用。 */
    fun cancel() {
        sendScope.cancel()
    }

    /** 清理过期缓存；仍超过观察阈值时记录缓存大小。 */
    fun cleanupProcessedCache(currentTime: Long) {
        processedNotifications.cleanupExpiredEntries(currentTime)
        if (processedNotifications.size > NotificationProcessedCache.CACHE_CLEANUP_THRESHOLD) {
            Logger.d(TAG, "[NotifyListener] 缓存大小: ${processedNotifications.size}")
        }
    }

    /** 监听连接时把全部活跃通知同步到历史，后台串行处理。 */
    fun syncActiveNotifications(actives: Array<StatusBarNotification>) {
        CoroutineScope(Dispatchers.Default).launch {
            for (sbn in actives) {
                processNotification(sbn, true)
            }
        }
    }

    /** 启动定时轮询活跃通知，返回任务句柄；每 30 秒一轮，跳过本应用通知。 */
    fun startPeriodicActiveSync(activeNotificationsProvider: () -> Array<StatusBarNotification>?): Job =
        CoroutineScope(Dispatchers.Default).launch {
            while (true) {
                delay(30000.milliseconds)
                val actives = activeNotificationsProvider()
                if (actives != null) {
                    for (sbn in actives) {
                        if (sbn.packageName == context.applicationContext.packageName) continue
                        processNotification(sbn, true)
                    }
                    // 定期清理过期缓存，避免内存泄漏
                    cleanupProcessedCache(System.currentTimeMillis())
                } else {
                    Logger.w(TAG, "[NotifyListener] 定时拉取 activeNotifications is null")
                }
            }
        }

    /** 处理一条系统通知；媒体通知直接分流，普通通知按过滤、去重、落库后转发。 */
    fun processNotification(
        sbn: StatusBarNotification,
        checkProcessed: Boolean = false,
    ) {
        val superIslandEnabled = getStorageBoolean(SuperIslandStorageKeys.ENABLED, true)
        val isMediaNotification = sbn.notification.category == Notification.CATEGORY_TRANSPORT
        if (isMediaNotification) {
            MediaNotificationHandler.processMediaNotification(context.applicationContext, { deviceManager }, sbn)
            return
        }

        val superIslandHandledAndStop = tryForwardSuperIsland(sbn, superIslandEnabled)
        if (superIslandHandledAndStop) {
            logSbnDetail("超级岛: 已按超级岛分支处理，跳过普通转发", sbn)
            return
        }

        if (!shouldProcess(sbn, checkProcessed)) {
            return
        }

        commitToHistoryAndForward(sbn)
    }

    /** 第三方通知被移除后的收尾：清理去重缓存，媒体通知发送结束包并关闭胶囊，其余通知尝试发送超级岛终止包。 */
    fun onNotificationRemoved(sbn: StatusBarNotification) {
        val notificationKey = notificationKey(sbn, "")
        processedNotifications.remove(notificationKey)
        Logger.v(TAG, "通知移除，从缓存中清理: sbnKey=${sbn.key}, pkg=${sbn.packageName}")

        val isMediaNotification = sbn.notification.category == Notification.CATEGORY_TRANSPORT
        if (isMediaNotification) {
            Logger.i(TAG, "媒体通知被移除，发送结束包: pkg=${sbn.packageName}")
            MediaMessageBuilder.sendMediaPlayEndNotification(deviceManager)
            if (MediaNotificationHandler.latestMediaSbn?.key == sbn.key) {
                MediaNotificationHandler.latestMediaSbn = null
            }
            // 关闭对应的胶囊展示：这一份投递结束了，来源随后重新投递的新内容仍应正常展示
            val sbnKey = notificationKey(sbn)
            FloatingReplicaManager.dismissBySource(sbnKey)
            Logger.i(TAG, "媒体通知被移除，关闭对应的浮窗条目: sbnKey=$sbnKey")
        } else {
            try {
                val superData =
                    try {
                        SuperIslandManager.extractSuperIslandData(sbn, context.applicationContext)
                    } catch (_: Exception) {
                        null
                    }
                if (superData != null) {
                    val deviceManager = deviceManager
                    val superPkg = superData.sourcePackage ?: "unknown"
                    LocalSuperIslandTracker.markInactive(superPkg)
                    SuperIslandMessageBuilder.sendSuperIslandEnd(
                        superPkg,
                        try {
                            context.applicationContext.packageName
                        } catch (_: Exception) {
                            null
                        },
                        System.currentTimeMillis(),
                        superData.paramV2Raw,
                        getNotificationTitle(sbn),
                        getNotificationText(sbn),
                        deviceManager,
                        featureIdOverride = notificationKey(sbn, ""),
                    )
                }
            } catch (e: Exception) {
                Logger.e(TAG, "超级岛: 发送终止包失败", e)
            }
        }
    }

    /**
     * 超级岛检测与转发。
     *
     * 返回 true 表示已按超级岛分支处理完（调用方只保留本机历史，不再走普通转发）；
     * 返回 false 表示继续按普通通知流程处理。
     */
    private fun tryForwardSuperIsland(
        sbn: StatusBarNotification,
        superIslandEnabled: Boolean,
    ): Boolean =
        superIslandEnabled &&
            try {
                if (sbn.packageName == context.applicationContext.packageName) {
                    false
                } else {
                    val superData = SuperIslandManager.extractSuperIslandData(sbn, context.applicationContext)
                    if (superData != null) {
                        Logger.i(TAG, "超级岛: 检测到超级岛数据，准备转发，pkg=${superData.sourcePackage}, title=${superData.title}")
                        superData.sourcePackage?.let { LocalSuperIslandTracker.markActive(it) }
                        try {
                            val deviceManager = deviceManager
                            val superPkg = superData.sourcePackage ?: "unknown"
                            // 严格以通知 sbn.key 作为会话键：一条系统通知只对应一座岛，内容变化不影响会话
                            val featureId = notificationKey(sbn, "")
                            // 图片处理（本地 URI 读取/Base64）可能在 IO 线程耗时，异步发送避免阻塞监听线程；
                            // sendSuperIslandData 内部已捕获全部异常
                            sendScope.launch {
                                sendMutex.withLock {
                                    SuperIslandMessageBuilder.sendSuperIslandData(
                                        context.applicationContext,
                                        superPkg,
                                        superData.appName ?: "超级岛",
                                        superData.title,
                                        superData.text,
                                        sbn.postTime,
                                        superData.paramV2Raw,
                                        (superData.picMap ?: emptyMap()),
                                        deviceManager,
                                        featureIdOverride = featureId,
                                    )
                                }
                            }
                        } catch (e: Exception) {
                            Logger.w(TAG, "超级岛: 转发超级岛数据失败: ${e.message}")
                        }
                        true
                    } else {
                        false
                    }
                }
            } catch (_: Exception) {
                false
            }

    /**
     * 本地过滤 + 去重缓存判定。
     *
     * 返回 true 表示应当继续转发；false 表示被过滤或已处理过，调用方应直接返回。
     * TTL 判断与缓存更新的顺序不可颠倒。
     */
    private fun shouldProcess(
        sbn: StatusBarNotification,
        checkProcessed: Boolean,
    ): Boolean {
        if (!BackendLocalFilter.shouldForwardBlocking(sbn, context.applicationContext, checkProcessed)) {
            if (Logger.enableFilteredNotificationLog) {
                logSbnDetail("法鸡-黑影 被过滤", sbn)
            }
            return false
        }
        val notificationKey = sbn.key ?: (sbn.id.toString() + sbn.packageName)
        val currentTime = System.currentTimeMillis()

        if (checkProcessed && processedNotifications.isRecentlyProcessed(notificationKey, currentTime)) {
            return false
        }

        processedNotifications.cleanupExpiredEntries(currentTime)
        processedNotifications.markProcessed(notificationKey, currentTime)

        return true
    }

    /** 写历史 + 转发（异步）；只有本地历史新增成功才转发到远端。 */
    private fun commitToHistoryAndForward(sbn: StatusBarNotification) {
        CoroutineScope(
            Dispatchers.Default + CoroutineExceptionHandler { _, e -> Logger.e(TAG, "[NotifyListener] 通知处理未预期异常", e) },
        ).launch {
            try {
                logSbnDetail("黑影 通过", sbn)
                val added = NotificationRepository.addNotification(sbn, context)
                if (added) {
                    forwardNotificationToRemoteDevices(sbn)
                } else {
                    Logger.i(TAG, "[NotifyListener] 本地已存在该通知，未转发到远程设备: sbnKey=${sbn.key}, pkg=${sbn.packageName}")
                }
            } catch (e: SQLiteException) {
                Logger.e(TAG, "[NotifyListener] 通知历史持久化失败", e)
            }
        }
    }

    private suspend fun forwardNotificationToRemoteDevices(sbn: StatusBarNotification) {
        Logger.i(TAG, "[NotifyListener] forwardNotificationToRemoteDevices called, sbnKey=${sbn.key}, pkg=${sbn.packageName}")
        val appName = AppListHelper.getApplicationLabel(context.applicationContext, sbn.packageName)
        MessageBuilder.sendNotificationMessage(
            context.applicationContext,
            sbn.packageName,
            appName,
            getNotificationTitle(sbn),
            getNotificationText(sbn),
            sbn.postTime,
            deviceManager,
            notificationKey(sbn),
        )
    }

    private fun getNotificationTitle(sbn: StatusBarNotification): String? = NotificationTextReader.getStringCompat(sbn.notification.extras, "android.title")

    private fun getNotificationText(sbn: StatusBarNotification): String? = NotificationTextReader.getNotificationTextWithVerifyCode(sbn)

    private fun logSbnDetail(
        prefix: String,
        sbn: StatusBarNotification,
    ) {
        val title = getNotificationTitle(sbn) ?: ""
        val text = getNotificationText(sbn) ?: ""
        Logger.d(TAG, "$prefix sbnKey=${sbn.key}, pkg=${sbn.packageName}, id=${sbn.id}, title=$title, text=$text")
    }
}
