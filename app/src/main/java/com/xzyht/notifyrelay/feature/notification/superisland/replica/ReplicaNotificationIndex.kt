package com.xzyht.notifyrelay.feature.notification.superisland.replica

import android.app.NotificationManager
import android.content.Context
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.domain.feature.notification.superisland.notification.SuperIslandNotificationIds
import com.xzyht.notifyrelay.feature.notification.superisland.notification.NotificationGenerator
import com.xzyht.notifyrelay.feature.notification.superisland.store.SuperIslandSourceStore

/**
 * 副本通知的索引查询与取消骨架。
 *
 * 统一 sourceId、notificationId 与 entryKey 的映射查询，以及按 id 取消系统通知的失败日志；
 * 调用方只保留触发入口与通道分支。
 */
internal object ReplicaNotificationIndex {
    private const val TAG = "超级岛通知管理"

    /** 取系统通知服务。 */
    fun notificationManager(context: Context): NotificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    /** 按通知 id 找所属 sourceId。 */
    fun sourceIdOfNotificationId(notificationId: Int): String? = SuperIslandSourceStore.findSourceIdByNotificationId(notificationId)

    /** 按通知 id 找浮窗条目键。 */
    fun entryKeyOfNotificationId(notificationId: Int): String? = SuperIslandSourceStore.getEntryKeyByNotificationId(notificationId)

    /** 按 sourceId 取关联的浮窗条目键。 */
    fun entryKeysOfSourceId(sourceId: String): List<String>? = SuperIslandSourceStore.getSourceIdEntryKeys(sourceId)

    /**
     * 取消单个系统通知；失败只记日志不抛出。
     *
     * @param failureMessage 失败日志前缀，保留各调用点原有文案。
     */
    fun cancel(
        context: Context,
        notificationId: Int,
        failureMessage: String,
    ) {
        try {
            notificationManager(context).cancel(notificationId)
        } catch (e: Exception) {
            Logger.w(TAG, failureMessage + ": " + e.message)
        }
    }

    /** 按固定复刻通知 id 取消并清理指定条目键的通知。 */
    fun cancelReplicaNotifications(
        context: Context,
        sourceId: String,
        entryKeys: List<String>?,
    ) {
        cancel(context, SuperIslandNotificationIds.replica(sourceId), "直接关闭传统复刻通知失败")
        val keys = entryKeys ?: listOf(sourceId)
        keys.forEach { entryKey ->
            NotificationGenerator.cancelReplicaNotification(context, entryKey)
        }
        if (keys.isEmpty()) {
            NotificationGenerator.clearAllReplicaNotifications(context)
        }
    }
}
