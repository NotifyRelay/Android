package com.xzyht.notifyrelay.feature.notification.superisland.replica

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.domain.feature.notification.superisland.replica.ReplicaTiming
import com.xzyht.notifyrelay.domain.feature.notification.superisland.replica.runReplicaCatching
import com.xzyht.notifyrelay.domain.feature.notification.superisland.replica.runReplicaCatchingSuspend
import com.xzyht.notifyrelay.feature.notification.superisland.SuperIslandConfigUtils
import com.xzyht.notifyrelay.feature.notification.superisland.SuperIslandDisplayPipeline
import com.xzyht.notifyrelay.feature.notification.superisland.floating.FloatingWindowManager
import com.xzyht.notifyrelay.feature.notification.superisland.formatter.SuperIslandDataFormatter
import com.xzyht.notifyrelay.feature.notification.superisland.notification.LiveUpdatesNotificationManager
import com.xzyht.notifyrelay.feature.notification.superisland.notification.NotificationGenerator
import com.xzyht.notifyrelay.feature.notification.superisland.store.ReplicaNotificationState
import com.xzyht.notifyrelay.feature.notification.superisland.store.ReplicaSourceLifecycle
import com.xzyht.notifyrelay.feature.notification.superisland.store.ReplicaTimeoutRegistry
import com.xzyht.notifyrelay.feature.notification.superisland.store.SuperIslandMappingStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

object FloatingReplicaNotificationManager {
    private const val TAG = "超级岛通知管理"

    fun sendNotification(
        context: Context,
        content: ReplicaDisplayContent,
        contentKey: String? = null,
    ) {
        CoroutineScope(Dispatchers.Main).launch {
            runReplicaCatchingSuspend(TAG, "发送通知") {
                // 展示管线（三通道共享）：本通道无额外前置守卫
                val dispatched =
                    SuperIslandDisplayPipeline.dispatch(
                        context = context,
                        request =
                            SuperIslandDisplayPipeline.DisplayRequest(
                                content = content,
                                channel = SuperIslandDisplayPipeline.Channel.NOTIFICATION,
                                tag = TAG,
                                contentKey = contentKey,
                                // 竞态守卫：协程 nextVersion 可能在 dismissBySource 的 removeSourceIdMappings 之后执行，
                                // 导致版本被 computeIfAbsent 重建、isLatestVersion 误判通过。
                                // 此处复检关闭窗口（dismissBySource 已登记关闭），命中即中止；
                                // 与展示入口同口径，只拦来源驱动的关闭
                                extraGuard = { ReplicaTtlRegistry.isSourceRecentlyClosed(content.sourceId, contentKey) },
                                abortMessage = "在异步发送期间被关闭，中止发送",
                                skipRefreshMessage = "内容无变更，跳过系统通知刷新",
                                registerMappingBeforeSend = true,
                                registerMappingOnSendFailure = true,
                                registerLiveUpdateMappingRegardlessOfSuccess = true,
                            ),
                    )

                if (!dispatched) return@runReplicaCatchingSuspend

                ReplicaTimeoutRegistry.timeoutJobs.remove(content.sourceId)?.cancel()
                val timeoutJob =
                    CoroutineScope(Dispatchers.Main).launch {
                        // 媒体撤回时限长于来源刷新周期：相等时每轮刷新前都先撤回一次，
                        // 表现为胶囊周期性消失后再被刷新拉回来。非媒体条目沿用原有较短的时限
                        delay(ReplicaTiming.viewTtlMs(SuperIslandDataFormatter.isMediaType(null, content.paramV2Raw)).milliseconds)
                        runReplicaCatching(TAG, "超时自动移除通知") {
                            FloatingReplicaManager.dismissBySourceInternal(content.sourceId, FloatingWindowManager.RemovalReason.TIMEOUT)
                        }
                    }
                ReplicaTimeoutRegistry.timeoutJobs[content.sourceId] = timeoutJob
            }
        }
    }

    fun closeNotificationsBySourceId(
        sourceId: String,
        reason: FloatingWindowManager.RemovalReason,
        entryKeys: List<String>?,
        context: Context?,
    ) {
        if (context != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                runReplicaCatching(TAG, "关闭Live Updates通知") {
                    // 单入口：dismiss 内部取消的正是 SuperIslandNotificationIds.liveUpdates(sourceId)，
                    // 原实现在此处再直接 cancel 同一 id 属重复操作（D7）
                    LiveUpdatesNotificationManager.dismiss(sourceId, context)
                }
            }

            runReplicaCatching(TAG, "关闭传统复刻通知") {
                ReplicaNotificationCloser.cancelReplicaNotifications(context, sourceId, entryKeys)
            }
        } else {
            Logger.w(TAG, "超级岛: 无法获取上下文，无法关闭通知: sourceId=$sourceId")
            ReplicaSourceLifecycle.removeSource(sourceId)
            val keys = entryKeys ?: listOf(sourceId)
            keys.forEach { entryKey ->
                SuperIslandMappingStore.entryKeyToNotificationId.remove(entryKey)
            }
        }

        // 通知已撤回，清理内容指纹，保证后续保活包（即使无变更）会重新发出通知
        ReplicaNotificationState.lastNotificationFingerprints.remove(sourceId)

        if (reason == FloatingWindowManager.RemovalReason.REMOTE || reason == FloatingWindowManager.RemovalReason.TIMEOUT) {
            ReplicaTtlRegistry.removeBlockedInstance(sourceId)
        }
    }

    fun closeNotificationByNotificationId(
        context: Context,
        notificationId: Int,
    ) {
        val sourceIdToStop = SuperIslandMappingStore.findSourceIdByNotificationId(notificationId)

        val isFloatingEnabled = SuperIslandConfigUtils.isFloatingWindowEnabled()

        if (!isFloatingEnabled) {
            if (sourceIdToStop != null) {
                FloatingReplicaManager.dismissBySourceInternal(sourceIdToStop, FloatingWindowManager.RemovalReason.MANUAL)
            } else {
                cancelReplicaNotificationById(context, notificationId)
            }
            return
        }

        if (sourceIdToStop != null) {
            NotificationGenerator.stopScrollUpdate(sourceIdToStop)
        }

        val entryKey =
            SuperIslandMappingStore.entryKeyToNotificationId.entries
                .find { it.value == notificationId }
                ?.key

        if (entryKey != null) {
            FloatingReplicaOverlayController.floatingWindowManager.removeEntry(entryKey, FloatingWindowManager.RemovalReason.MANUAL)
        } else {
            Logger.w(TAG, "超级岛: 未找到通知ID对应的浮窗条目，notificationId=$notificationId")
        }
    }

    /** 直接撤下无法归属到来源的系统通知；失败只记日志不抛出。 */
    private fun cancelReplicaNotificationById(
        context: Context,
        notificationId: Int,
    ) {
        try {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.cancel(notificationId)
        } catch (e: Exception) {
            Logger.w(TAG, "超级岛: 直接关闭通知失败: " + e.message)
        }
    }
}
