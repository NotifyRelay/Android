package com.xzyht.notifyrelay.feature.notification.superisland.replica

import android.content.Context
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.util.PermissionHelper
import com.xzyht.notifyrelay.domain.feature.notification.superisland.replica.runReplicaCatching
import com.xzyht.notifyrelay.domain.feature.notification.superisland.replica.runReplicaCatchingSuspend
import com.xzyht.notifyrelay.feature.notification.superisland.SuperIslandConfigUtils
import com.xzyht.notifyrelay.feature.notification.superisland.SuperIslandDisplayPipeline
import com.xzyht.notifyrelay.feature.notification.superisland.floating.FloatingWindowManager
import com.xzyht.notifyrelay.feature.notification.superisland.notification.NotificationGenerator
import com.xzyht.notifyrelay.feature.notification.superisland.store.ReplicaHiddenEntryStore
import com.xzyht.notifyrelay.feature.notification.superisland.store.ReplicaSourceLifecycle
import com.xzyht.notifyrelay.feature.notification.superisland.store.ReplicaWindowContext
import com.xzyht.notifyrelay.feature.notification.superisland.store.SuperIslandMappingStore
import com.xzyht.notifyrelay.feature.notification.superisland.store.SuperIslandSourceStore
import com.xzyht.notifyrelay.superislandui.island.model.component.MediaProgress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 浮窗通道的展示与切换编排。
 *
 * 展示前校验浮窗开关、会话屏蔽与悬浮窗权限，在协程起点备好生命周期所有者，
 * 再交给三通道共享的 [SuperIslandDisplayPipeline] 执行版本守卫、图片入库、格式化与通知发送；
 * 内容就绪后在主线程登记条目与映射并更新 overlay 容器。
 * 切换在浮窗关闭且处于列表模式时改为切换列表通知；隐藏与恢复通过隐藏条目快照完成。
 * 持有并配置唯一的 [FloatingWindowManager]：条目清空时移除 overlay 容器并清理复刻通知；
 * 条目移除时清理对应系统通知、展示内容缓存、来源映射并通知关闭侧处理移除原因。
 */
internal object FloatingReplicaOverlayController {
    private const val TAG = FloatingOverlayHost.TAG

    /** 唯一的浮窗条目存储与调度器，供三通道展示与通知关闭直接操作。 */
    val floatingWindowManager = FloatingWindowManager()

    private val overlayHost = FloatingOverlayHost(floatingWindowManager) { key -> onEntryClicked(key) }

    init {
        floatingWindowManager.onEntriesEmpty = {
            overlayHost.removeOverlayContainer()
            NotificationGenerator.clearAllReplicaNotifications(overlayHost.overlayContext)
        }
        floatingWindowManager.onEntryRemoved = { key, reason ->
            if (reason != FloatingWindowManager.RemovalReason.HIDDEN) {
                val context = overlayHost.overlayContext
                if (context != null) {
                    NotificationGenerator.cancelReplicaNotification(context, key)
                } else {
                    SuperIslandMappingStore.entryKeyToNotificationId.remove(key)
                }
                // 浮窗自身的自动移除（12s/45s）不经过 dismissBySourceInternal，
                // 必须在此同步移除展示内容缓存，否则切换通道时会把已消失的条目重新展示出来
                ReplicaDisplayCache.remove(key)
            }

            val sourceIdsToBlock = ReplicaSourceLifecycle.removeEntryMapping(key)
            sourceIdsToBlock?.forEach { sourceId ->
                ReplicaNotificationCloser.handleRemovalReason(sourceId, reason)
            }
        }
        ReplicaWindowContext.setOverlayView(null)
    }

    fun showFloatingInternal(
        context: Context,
        content: ReplicaDisplayContent,
        isRestoring: Boolean = false,
        mediaProgress: MediaProgress? = null,
        contentKey: String? = null,
    ) {
        runReplicaCatching(TAG, "显示浮窗") {
            if (!SuperIslandConfigUtils.isFloatingWindowEnabled()) {
                Logger.i(TAG, "超级岛: 浮窗功能已关闭，不创建浮窗, sourceId=${content.sourceId}")
                return@runReplicaCatching
            }

            if (!isRestoring && content.sourceId.isNotBlank() && ReplicaTtlRegistry.isInstanceBlocked(content.sourceId)) {
                Logger.i(TAG, "超级岛: instanceId=${content.sourceId} 已在本轮会话中被屏蔽，忽略展示")
                return@runReplicaCatching
            }

            if (!PermissionHelper.checkOverlayPermission(context)) {
                Logger.i(TAG, "超级岛: 无悬浮窗权限，尝试请求权限")
                overlayHost.requestOverlayPermission(context)
                return@runReplicaCatching
            }

            CoroutineScope(Dispatchers.Main).launch {
                runReplicaCatchingSuspend(TAG, "显示浮窗(协程)") {
                    // overlay 生命周期所有者在协程起点（图片入库之前）备好，保持在 dispatch 之前。
                    overlayHost.ensureLifecycleOwner()

                    // 展示管线（三通道共享）：本通道需额外保证「条目此前已存在」才允许跳过通知刷新
                    SuperIslandDisplayPipeline.dispatch(
                        context = context,
                        request =
                            SuperIslandDisplayPipeline.DisplayRequest(
                                content = content,
                                mediaProgress = mediaProgress,
                                channel = SuperIslandDisplayPipeline.Channel.FLOATING,
                                tag = TAG,
                                isRestoring = isRestoring,
                                contentKey = contentKey,
                                requireEntryExistedBefore = true,
                                titleFallback = null,
                                textFallback = null,
                                // 竞态守卫：协程 nextVersion 可能在 dismissBySource 的 removeSourceIdMappings 之后执行，
                                // 导致版本被 computeIfAbsent 重建、isLatestVersion 误判通过。
                                // 此处复检关闭窗口（dismissBySource 已登记关闭），命中即中止；
                                // 浮窗通道与展示入口同口径，认全部关闭原因
                                extraGuard = { ReplicaTtlRegistry.isSourceRecentlyClosed(content.sourceId, contentKey) },
                                abortMessage = "在异步发送期间被关闭，中止显示",
                                skipRefreshMessage = "内容无变更，跳过系统通知刷新，仅重置内部撤回计时器",
                                onContentReady = { resolved ->
                                    // 记录更新前浮窗条目是否已存在：存在说明系统通知已发出过，保活包无变更时可跳过通知刷新
                                    val entryExistedBefore = floatingWindowManager.getEntry(content.sourceId) != null

                                    floatingWindowManager.addOrUpdateEntry(
                                        key = content.sourceId,
                                        paramV2 = resolved.paramV2,
                                        paramV2Raw = resolved.formattedData.paramV2Raw,
                                        picMap = resolved.formattedData.resolvedPicMap,
                                        isExpanded = !content.isLocked && !resolved.summaryOnly,
                                        summaryOnly = resolved.summaryOnly,
                                        business = resolved.paramV2?.business,
                                        title = resolved.displayTitle,
                                        text = resolved.displayText,
                                        appName = content.appName,
                                        mediaProgress = resolved.mediaProgress,
                                        // 与本条内容的来源记录同一接收时刻：计时器换算到本地时钟
                                        receivedAtMs = SuperIslandSourceStore.receivedAtOf(content.sourceId) ?: System.currentTimeMillis(),
                                    )

                                    SuperIslandMappingStore.addSourceIdMapping(content.sourceId, content.sourceId)

                                    overlayHost.addOrUpdateEntry(context)

                                    entryExistedBefore
                                },
                                // 浮窗通道的 entry 映射已在 onContentReady 内登记
                                registerMappingBeforeSend = false,
                                registerMappingOnSendFailure = true,
                                registerLiveUpdateMappingRegardlessOfSuccess = true,
                            ),
                    )
                }
            }
        }
    }

    fun toggleFloating(
        context: Context,
        content: ReplicaDisplayContent,
    ) {
        val sourceId = content.sourceId
        if (!SuperIslandConfigUtils.isFloatingWindowEnabled()) {
            if (SuperIslandConfigUtils.isNotificationListMode()) {
                FloatingReplicaListModeManager.switchNotificationInList(context.applicationContext)
            } else {
                Logger.i(TAG, "超级岛: 浮窗功能已关闭，不处理浮窗状态切换, sourceId=$sourceId")
            }
            return
        }

        runReplicaCatching(TAG, "切换浮窗状态") {
            val entryKeys = SuperIslandMappingStore.getSourceIdEntryKeys(sourceId)
            val isShowing = entryKeys?.any { floatingWindowManager.getEntry(it) != null } == true

            if (isShowing) {
                val entry = floatingWindowManager.getEntry(sourceId)
                if (entry != null) {
                    ReplicaHiddenEntryStore.hiddenEntries[sourceId] = entry
                }

                FloatingReplicaManager.dismissBySourceInternal(sourceId, FloatingWindowManager.RemovalReason.HIDDEN)
            } else {
                ReplicaTtlRegistry.removeBlockedInstance(sourceId)

                val existingEntry = ReplicaHiddenEntryStore.hiddenEntries[sourceId]
                if (existingEntry != null) {
                    showFloatingInternal(
                        context = context,
                        content =
                            ReplicaDisplayContent(
                                sourceId = sourceId,
                                title = existingEntry.title,
                                text = existingEntry.text,
                                paramV2Raw = existingEntry.paramV2Raw,
                                picMap = existingEntry.picMap,
                                appName = existingEntry.appName,
                            ),
                        isRestoring = true,
                    )
                    ReplicaHiddenEntryStore.hiddenEntries.remove(sourceId)
                } else {
                    showFloatingInternal(
                        context = context,
                        content = content,
                        isRestoring = true,
                    )
                }
            }
        }
    }

    /**
     * 移除某 sourceId 的全部浮窗条目，仅操作窗口条目与登记，不含通道判定与通知关闭。
     *
     * @param removeMappings 条目移除后是否同时清空该 sourceId 的映射
     */
    fun removeFloatingEntries(
        sourceId: String,
        reason: FloatingWindowManager.RemovalReason,
        entryKeys: List<String>?,
        removeMappings: Boolean,
    ) {
        if (entryKeys != null) {
            entryKeys.forEach { entryKey ->
                floatingWindowManager.removeEntry(entryKey, reason)
            }
            if (removeMappings) {
                ReplicaSourceLifecycle.removeSource(sourceId)
            }
        } else {
            floatingWindowManager.removeEntry(sourceId, reason)
        }
    }

    private fun onEntryClicked(key: String) {
        val entry = floatingWindowManager.getEntry(key)
        if (entry == null) {
            return
        }
        floatingWindowManager.toggleEntryExpanded(key)
    }
}
