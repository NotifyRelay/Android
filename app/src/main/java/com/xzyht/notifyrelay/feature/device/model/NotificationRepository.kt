package com.xzyht.notifyrelay.feature.device.model

import android.app.Notification
import android.content.Context
import android.database.sqlite.SQLiteException
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.xzyht.notifyrelay.feature.notification.filter.BackendRemoteFilter
import com.xzyht.notifyrelay.sync.notification.data.NotificationRecord
import kotlinx.coroutines.runBlocking
import notifyrelay.base.log.Logger
import notifyrelay.base.util.AppListHelper
import notifyrelay.data.database.repository.DatabaseRepository
import notifyrelay.domain.feature.notification.filter.RemoteFilterPortRegistry

/**
 * 通知历史仓库（原 NotificationData.kt）。
 *
 * 持有内存态（[notifications] / [currentDevice] / [deviceList]）与设备列表扫描，并承担历史记录的写入与推送。
 *
 * 历史页面的增删不经本对象：分页源直接读库，删除由历史端口落库后推送变更信号。
 * 内存态服务于去重、缓存清理与同步，不是界面数据源。
 * - 持久化写入（syncToCache）→ [NotificationPersistence]
 * - 文本/验证码读取 → [NotificationTextReader]
 * - 缓存与老化清理 → [NotificationCacheCleaner]
 *
 * **锁契约**：本对象自身的监视器只覆盖带 `@Synchronized` 的方法——
 * [notifyHistoryChanged] / [addNotification] / [init] / [syncToCache] / [getNotificationsByDevice]。
 * 被调用对象（[NotificationPersistence] / [NotificationCacheCleaner]）**不自持锁**，
 * 其线程安全完全依赖调用方已持有本对象监视器；`@Synchronized` + `runBlocking` 的组合不得新增第二把锁。
 *
 * 以下方法**刻意不加** `@Synchronized`：
 * - [scanDeviceList]：仅刷新 `deviceList` 展示数据，调用点分散（UI 协程 / 通知处理协程），
 *   且 [init] 与 [syncToCache] 内部已在持锁状态下调用它，故其本体不加锁。
 * - 属性访问器 [notifications] / [currentDevice] / [deviceList]：不加锁。
 *
 * 注意：`deviceList` 的 `clear() + addAll()` 非原子，理论上并发调用 [scanDeviceList] 时
 * UI 可能观察到中间状态；因其仅用于设备列表展示，影响可忽略。
 */
object NotificationRepository {
    // 内存态（Compose 快照列表，UI 直接观察）
    val notifications: SnapshotStateList<NotificationRecord> = mutableStateListOf()

    var currentDevice: String = "本机"

    val deviceList: MutableList<String> = mutableListOf("本机")

    /**
     * 主动刷新指定设备的通知历史并推送到StateFlow
     */
    @Synchronized
    fun notifyHistoryChanged(
        deviceKey: String,
        context: Context,
    ) {
        // 只允许刷新 currentDevice 的内容，禁止外部刷新非 currentDevice
        val realKey = currentDevice
        try {
            val store = NotificationRecordStore.getInstance(context)
            val history = runBlocking { store.getAll(if (realKey == "本机") "local" else realKey) }
            val mapped =
                history.map {
                    NotificationRecord(
                        key = it.key,
                        packageName = it.packageName,
                        appName = it.appName,
                        title = it.title,
                        text = it.text,
                        time = it.time,
                        device = it.device,
                    )
                }
            // 历史页经分页源直接读库，这里只维护内存态供去重与缓存清理使用
            notifications.clear()
            notifications.addAll(mapped)
            // Logger.d("NotifyRelay", "notifyHistoryChanged device=$realKey, 加载数量=${mapped.size}")
        } catch (e: Exception) {
            notifications.clear()
            Logger.e("NotifyRelay", "notifyHistoryChanged 失败", e)
        }
    }

    /**
     * 新增通知到历史记录（支持监听服务调用）
     * @return true 表示本地历史中原本不存在该通知（即为新增）
     */
    @Synchronized
    fun addNotification(
        sbn: StatusBarNotification,
        context: Context,
    ): Boolean {
        val notification = sbn.notification
        val time = sbn.postTime

        // title 读取使用严格版（不吞异常），保持拆分前内联版的异常语义（见 NotificationTextReader.getStringCompatStrict）
        val title = NotificationTextReader.getStringCompatStrict(notification.extras, Notification.EXTRA_TITLE)
        // 使用 getNotificationTextWithVerifyCode 读取文本，优先读取 verify_code 字段
        val text = NotificationTextReader.getNotificationTextWithVerifyCode(sbn)
        val packageName = sbn.packageName
        val device = "本机"
        // 本地通知的 key 也需要包含设备信息，确保不同设备的相同通知不会冲突
        val key = ((sbn.key ?: (sbn.id.toString() + sbn.packageName)) + "_" + time.toString()) + "_" + device
        val appName: String = AppListHelper.getApplicationLabel(context, packageName)
        val record =
            NotificationRecord(
                key = key,
                packageName = packageName,
                appName = appName,
                title = title, // 这里始终用实际通知标题
                text = text,
                time = time,
                device = device,
            )
        // 改进判重逻辑：对于活跃通知，允许时间戳有一定差异（5秒内），避免因时间戳微差导致重复
        // 注意：这里不删除历史记录，只是不添加重复的通知
        var existed = false
        val timeTolerance = 5000L // 5秒容差
        notifications.forEach {
            if (it.packageName == packageName &&
                (it.title ?: "") == (title ?: "") &&
                (it.text ?: "") == (text ?: "")
            ) {
                // 时间戳在容差范围内认为相同
                if (Math.abs(it.time - time) <= timeTolerance) {
                    existed = true
                    Logger.i("回声 NotifyRelay", "[判重] 发现重复通知，不添加到历史: key=${it.key}, pkg=${it.packageName}, title=${it.title}, text=${it.text}, time差=${Math.abs(it.time - time)}ms")
                }
            }
        }

        // 只有在没有重复时才添加新通知
        if (!existed) {
            notifications.removeAll {
                it.key == key ||
                    (
                        it.packageName == packageName &&
                            (it.title ?: "") == (title ?: "") &&
                            (it.text ?: "") == (text ?: "") &&
                            Math.abs(it.time - time) <= timeTolerance
                    )
            }
            notifications.add(0, record)
            syncToCache(context)
            // 被动去重：仅在智能去重开启时，通知 BackendRemoteFilter 检查是否命中可撤回队列并撤回复刻通知
            try {
                if (RemoteFilterPortRegistry.current?.enableDedup == true) {
                    BackendRemoteFilter
                        .onLocalNotificationEnqueued(title, text, packageName, time, context)
                } else {
                    // Logger.d("NotifyRelay", "智能去重已关闭，跳过被动去重推送")
                }
            } catch (e: Exception) {
                Logger.e("NotifyRelay", "调用 onLocalNotificationEnqueued 失败", e)
            }

            // 限制每个包名的通知数量为80。
            // 单独 try/catch：仅捕获数据库异常（SQLiteException），裁剪失败不应阻断下方的 notifyHistoryChanged——
            // 此时内存（notifications/syncToCache）已更新，若直接抛出会导致 UI 不刷新、内存与界面不一致。
            // 其他异常（包括 IllegalStateException）继续向上传播，交由调用方处置。
            // 原有唯一调用方（NotifyRelayNotificationListenerService.commitToHistoryAndForward）本身
            // 已捕获并记录本方法的异常，故此处置为记录后继续，实际对外行为不变。
            try {
                val repository = DatabaseRepository.getInstance()
                runBlocking {
                    repository.deleteOldestNotificationsByPackageAndDevice(packageName, device, 80)
                }
            } catch (e: SQLiteException) {
                Logger.e("NotifyRelay", "裁剪包名历史记录失败（内存已更新，继续刷新UI）", e)
            }
        }

        notifyHistoryChanged(device, context)
        return !existed
    }

    /**
     * 扫描并刷新设备列表。
     *
     * 设备列表来自 [DeviceConnectionManager] 暴露的 core 快照投影（已配对 uuid 集合）。
     *
     * 注意：不加 `@Synchronized`（与拆分前一致）。[init] / [syncToCache] 在持锁状态下也会调用它，
     * 若在此加锁会与自身监视器重入叠加；`deviceList` 的 clear+addAll 非原子，仅影响 UI 展示瞬时一致性。
     */
    fun scanDeviceList(context: Context) {
        val found = mutableSetOf<String>()
        found.add("本机")

        try {
            com.xzyht.notifyrelay.feature.device.service.DeviceConnectionManagerSingleton
                .getDeviceQuery(context)
                .getPairedDeviceUuids()
                .forEach { uuid ->
                    if (uuid.isNotEmpty() && uuid != "本机") {
                        found.add(uuid)
                    }
                }
        } catch (e: Exception) {
            Logger.w("NotifyRelay", "[scanDeviceList] 获取已认证设备失败", e)
        }

        // 保证本机在首位
        val sorted = found.sortedWith(compareBy({ if (it == "本机") 0 else 1 }, { it }))
        Logger.i("NotifyRelay", "[scanDeviceList] found devices: $sorted")
        deviceList.clear()
        deviceList.addAll(sorted)
    }

    private var hasCleanedUpOldNotifications = false

    @Synchronized
    fun init(context: Context) {
        try {
            scanDeviceList(context)
            // 主动加载本地历史到内存，保证判重有效
            val store = NotificationRecordStore.getInstance(context)
            val localList =
                runBlocking {
                    store.readAll("本机").map {
                        NotificationRecord(
                            key = it.key,
                            packageName = it.packageName,
                            appName = it.appName,
                            title = it.title,
                            text = it.text,
                            time = it.time,
                            device = it.device,
                        )
                    }
                }
            notifications.clear()
            notifications.addAll(localList)

            // 清理历史通知，确保每个包名的通知数量不超过80条
            if (!hasCleanedUpOldNotifications) {
                runBlocking {
                    cleanupOldNotifications(context)
                }
                hasCleanedUpOldNotifications = true
            }
        } catch (e: Exception) {
            notifications.clear()
        }
    }

    /**
     * 将当前通知列表同步到本地缓存
     */
    @Synchronized
    internal fun syncToCache(context: Context) {
        NotificationPersistence.syncToCache(context, notifications, currentDevice)
    }

    /**
     * 获取指定设备的通知列表
     */
    @Synchronized
    fun getNotificationsByDevice(device: String): List<NotificationRecord> {
        val filtered = notifications.filter { it.device == device }
        Logger.i("NotifyRelay", "[getNotificationsByDevice] device=$device, found=${filtered.size}")
        return filtered
    }

    // 缓存清理回调（委托给 NotificationCacheCleaner）
    fun registerCacheCleaner(cleaner: (Set<String>) -> Unit) {
        NotificationCacheCleaner.registerCacheCleaner(cleaner)
    }

    private fun clearProcessedCache(notificationKeys: Set<String>) {
        NotificationCacheCleaner.clearProcessedCache(notificationKeys)
    }

    private fun clearProcessedCacheAll() {
        NotificationCacheCleaner.clearProcessedCacheAll()
    }

    private suspend fun cleanupOldNotifications(context: Context) {
        NotificationCacheCleaner.cleanupOldNotifications(context, deviceList)
    }
}
