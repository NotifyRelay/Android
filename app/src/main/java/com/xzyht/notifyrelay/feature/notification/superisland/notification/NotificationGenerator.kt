package com.xzyht.notifyrelay.feature.notification.superisland.notification

import android.R
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.domain.feature.notification.superisland.notification.SuperIslandNotificationIds
import com.xzyht.notifyrelay.feature.notification.NotificationChannels
import com.xzyht.notifyrelay.feature.notification.superisland.SuperIslandConfigUtils
import com.xzyht.notifyrelay.feature.notification.superisland.floating.FloatingWindowManager
import com.xzyht.notifyrelay.feature.notification.superisland.store.ReplicaNotificationState
import com.xzyht.notifyrelay.feature.notification.superisland.store.SuperIslandMappingStore
import com.xzyht.notifyrelay.feature.notification.superisland.store.SuperIslandSourceStore
import com.xzyht.notifyrelay.superislandui.island.model.core.ParamV2
import kotlinx.coroutines.CancellationException

/**
 * 通知生成器，负责处理超级岛通知的生成和注入
 *
 * 耦合逻辑说明:
 * 1. 浮窗功能与通知点击事件的耦合:
 *    - 当浮窗功能开启时，为通知设置点击意图和删除意图
 *    - 点击意图 action = com.xzyht.notifyrelay.ACTION_TOGGLE_FLOATING
 *    - 删除意图 action = com.xzyht.notifyrelay.ACTION_CLOSE_NOTIFICATION
 *    - 这些意图会触发 NotificationBroadcastReceiver 中的相应处理逻辑
 *
 * 2. 通知与浮窗的去耦合:
 *    - 通过 SUPER_ISLAND_FLOATING_WINDOW_KEY 开关控制浮窗功能
 *    - 浮窗功能关闭时，不设置与浮窗关联的通知点击和关闭意图
 *    - 浮窗功能关闭时，仅创建基础通知，不添加与浮窗相关的功能
 *
 * 配置/意图由 [NotificationIntentFactory] 负责，媒体分支由 [MediaReplicaNotifier] 负责，
 * 非媒体分支由 [GeneralReplicaNotifier] 负责，滚动更新由 [ReplicaScrollUpdater] 负责。
 * 小图标的反射注入由 [ReplicaSmallIconWriter] 负责，
 * 位图下载由 [ReplicaIconBitmapLoader] 负责，胶囊通知重建由 [ReplicaCapsuleNotificationBuilder] 负责，共享缓存由 [ReplicaIconCache] 负责。
 */
object NotificationGenerator {
    private const val TAG = "超级岛通知生成"

    // 通知渠道ID
    internal const val NOTIFICATION_CHANNEL_ID = NotificationChannels.SUPER_ISLAND_REPLICA

    /**
     * 停止滚动更新（委托给 [ReplicaScrollUpdater]）
     */
    fun stopScrollUpdate(key: String) {
        ReplicaScrollUpdater.stopScrollUpdate(key)
    }

    /**
     * 清理所有滚动更新（委托给 [ReplicaScrollUpdater]）
     */
    fun clearAllScrollUpdates() {
        ReplicaScrollUpdater.clearAllScrollUpdates()
    }

    /**
     * 组装一条复刻通知的展示内容。
     *
     * 接收时刻取来源存储的登记值：同一份内容无论走通用还是媒体分支、
     * 是否因滚动而重建，计时器都用同一个本地基准。
     */
    private fun replicaContentFor(
        sourceId: String,
        title: String?,
        text: String?,
        appName: String?,
        paramV2: ParamV2?,
        paramV2Raw: String?,
        picMap: Map<String, String>?,
    ): ReplicaContent =
        ReplicaContent(
            title = title,
            text = text,
            appName = appName,
            paramV2Raw = paramV2Raw,
            picMap = picMap,
            paramV2 = paramV2,
            localSampleMs =
                SuperIslandSourceStore.receivedAtOf(sourceId)
                    ?: System.currentTimeMillis(),
        )

    /**
     * 发送复刻通知，与原通知保持一致
     * @return 通知ID，如果发送失败则返回null
     */
    internal suspend fun sendReplicaNotification(
        context: Context,
        key: String,
        title: String?,
        text: String?,
        appName: String?,
        paramV2: ParamV2?,
        paramV2Raw: String?,
        picMap: Map<String, String>?,
        sourceId: String,
        floatingWindowManager: FloatingWindowManager,
        overrideNotificationId: Int? = null,
    ): Int? {
        try {
            // 验证规范信息注入开关状态，确保至少有一种开启
            SuperIslandConfigUtils.validateSpecInjectionSwitches()

            // 共享通知ID模式下（列表模式），清理旧的滚动任务避免冲突
            if (overrideNotificationId != null) {
                ReplicaScrollUpdater.stopOtherScrollUpdatesExcept(key)
            }

            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            // 生成唯一的通知ID（列表模式使用固定ID，以便原地更新）
            // ID 推导统一由 SuperIslandNotificationIds 提供，避免与 Live Updates 通道区间重叠
            val notificationId = overrideNotificationId ?: SuperIslandNotificationIds.replica(key)

            // 计算点击/删除意图所需的条件标志位（D3：唯一判定在 SuperIslandConfigUtils）
            val needClickIntent = SuperIslandConfigUtils.needClickIntent()

            // 创建点击意图，用于处理用户点击通知时切换浮窗或切换列表
            val contentIntent =
                NotificationIntentFactory.createContentIntent(
                    context = context,
                    key = key,
                    title = title,
                    text = text,
                    appName = appName,
                    paramV2Raw = paramV2Raw,
                    picMap = picMap,
                    floatingWindowManager = floatingWindowManager,
                    sourceId = sourceId,
                )

            val pendingContentIntent =
                NotificationIntentFactory.createPendingContentIntent(
                    context = context,
                    notificationId = notificationId,
                    contentIntent = contentIntent,
                )

            // 检查是否为媒体类型的超级岛浮窗
            val isMediaType = paramV2?.business == "media"

            // 创建删除意图，用于处理用户移除通知时关闭浮窗
            val deleteIntent =
                if (needClickIntent) {
                    NotificationIntentFactory.createDeleteIntent(context, notificationId)
                } else {
                    null
                }

            // 统一使用"超级岛复刻"通知渠道
            NotificationChannels.ensure(context, NOTIFICATION_CHANNEL_ID, "超级岛复刻", NotificationManager.IMPORTANCE_HIGH)

            if (isMediaType) {
                // 检查规范信息注入模式
                val isLiveUpdatesEnabled = SuperIslandConfigUtils.isLiveUpdatesSpecInjectionEnabled()

                val builder =
                    NotificationCompat
                        .Builder(context, NOTIFICATION_CHANNEL_ID)
                        .setContentText(title ?: "未知")
                        .setSmallIcon(R.drawable.stat_notify_more) // 使用系统默认图标
                        // 调整为不可被一键清除的属性，只能手动划去
                        .setOngoing(true) // 不允许通知被一键清除
                        .setPriority(NotificationCompat.PRIORITY_MAX)
                        .setShowWhen(false)
                        .setWhen(System.currentTimeMillis())
                        .setOnlyAlertOnce(true)
                        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                        .apply {
                            // 仅在 Live Updates 模式下设置提升标记；
                            // 超级岛模式设置后 SystemUI 会误判为 LiveUpdates 类并用 custom 结构渲染（左岛空白）
                            if (isLiveUpdatesEnabled) {
                                setRequestPromotedOngoing(true)
                            }
                        }

                // 浮窗或列表模式下设置删除意图和点击意图
                if (needClickIntent) {
                    builder
                        .setDeleteIntent(deleteIntent)
                        .setContentIntent(pendingContentIntent)
                }

                // 构建通知（媒体分支的具体逻辑见 [MediaReplicaNotifier]）
                val notification =
                    MediaReplicaNotifier.build(
                        context = context,
                        builder = builder,
                        content = replicaContentFor(sourceId, title, text, appName, paramV2, paramV2Raw, picMap),
                        key = key,
                        notificationId = notificationId,
                        notificationManager = notificationManager,
                    )

                // 发送通知
                notificationManager.notify(notificationId, notification)
            } else {
                // 非媒体类型，使用原来的通知渠道和构建方式
                val builder =
                    NotificationCompat
                        .Builder(context, NOTIFICATION_CHANNEL_ID)
                        // 具体标题/内容/smallIcon/chronometer 等由 [GeneralReplicaNotifier] 设置
                        .setOnlyAlertOnce(true)
                        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

                // 浮窗或列表模式下设置删除意图和点击意图
                if (needClickIntent) {
                    builder
                        .setDeleteIntent(deleteIntent)
                        .setContentIntent(pendingContentIntent)
                }

                // 构建通知（非媒体分支的具体逻辑见 [GeneralReplicaNotifier]）
                val notification =
                    GeneralReplicaNotifier.build(
                        context = context,
                        builder = builder,
                        content = replicaContentFor(sourceId, title, text, appName, paramV2, paramV2Raw, picMap),
                    )

                // 发送通知
                notificationManager.notify(notificationId, notification)
            }

            // 保存entryKey到notificationId的映射
            SuperIslandMappingStore.entryKeyToNotificationId[key] = notificationId

            return notificationId
        } catch (e: CancellationException) {
            // 协程取消必须原样抛出，避免被下面的 catch(Exception) 吞掉后继续执行 notify 流程
            throw e
        } catch (e: Exception) {
            Logger.w(TAG, "超级岛 发送复刻通知失败: ${e.message}")
            return null
        }
    }

    /**
     * 取消复刻通知
     */
    internal fun cancelReplicaNotification(
        context: Context,
        key: String,
    ) {
        try {
            val notificationId =
                SuperIslandMappingStore.entryKeyToNotificationId.remove(key)
            if (notificationId != null) {
                val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                notificationManager.cancel(notificationId)
                // 停止对应的滚动更新
                stopScrollUpdate(key)
            }
        } catch (e: Exception) {
            Logger.w(TAG, "超级岛 取消复刻通知失败: ${e.message}")
        }
    }

    /**
     * 清除所有复刻通知
     */
    internal fun clearAllReplicaNotifications(context: Context?) {
        try {
            if (context != null) {
                val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

                // 取消所有映射中的通知
                val allIds = HashMap(SuperIslandMappingStore.entryKeyToNotificationId)
                allIds.forEach { (key, notificationId) ->
                    notificationManager.cancel(notificationId)
                    // 停止对应的滚动更新
                    stopScrollUpdate(key)
                }
            }

            // 清空映射
            SuperIslandMappingStore.entryKeyToNotificationId.clear()
            // 清空所有内容指纹
            ReplicaNotificationState.lastNotificationFingerprints.clear()
            // 清空所有滚动更新
            clearAllScrollUpdates()
        } catch (e: Exception) {
            Logger.w(TAG, "超级岛 清除所有复刻通知失败: ${e.message}")
        }
    }
}
