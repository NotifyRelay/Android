package com.xzyht.notifyrelay.sync.notification

import android.content.Context
import com.xzyht.notifyrelay.feature.appslist.sync.IconSyncManager
import com.xzyht.notifyrelay.feature.device.model.NotificationRepository
import com.xzyht.notifyrelay.feature.device.repository.remoteNotificationFilter
import com.xzyht.notifyrelay.feature.device.repository.replicateNotification
import com.xzyht.notifyrelay.feature.device.service.DeviceConnectionManager
import com.xzyht.notifyrelay.feature.notification.filter.BackendRemoteFilter
import com.xzyht.notifyrelay.nativecore.device.appsync.InboundNotificationProcessor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import notifyrelay.base.log.Logger
import notifyrelay.base.util.PermissionHelper
import notifyrelay.domain.feature.notification.chat.ChatMemory
import notifyrelay.domain.feature.notification.filter.LocalForwardPortRegistry
import notifyrelay.domain.feature.notification.filter.RemoteFilterPortRegistry
import kotlin.time.Duration.Companion.milliseconds

/**
 * 远程通知处理管线（单条通知级别，不负责网络收发）。
 */
object NotificationProcessor {
    private const val TAG = "NotificationProcessor"

    /** 标题归一：口径的唯一实现在 core；core 未就绪时原样使用。 */
    private fun normalizeTitle(title: String?): String = LocalForwardPortRegistry.current?.normalizeTitle(title ?: "") ?: (title ?: "")

    data class NotificationInput(
        val header: String?,
        val rawData: String,
        val remoteUuid: String?,
    )

    fun process(
        context: Context,
        manager: DeviceConnectionManager,
        scope: CoroutineScope,
        input: NotificationInput,
        notificationCallbacks: Collection<(String) -> Unit>,
    ) {
        val (header, data, remoteUuid) = input

        // data 已由 ProtocolRouter 解密为明文，直接处理；返回值为落库记录与已入库检定结果
        val inbound = handleJsonLevel(context, manager, header, data, remoteUuid)

        // 已入库检定：命中则跳过复刻到系统通知中心（历史与聊天记忆照常）
        if (inbound == null) {
            handleFilterAndReplicate(context, manager, scope, data, remoteUuid)
        } else if (inbound.duplicate) {
            Logger.d(TAG, "远端通知已入库，跳过复刻: pkg=" + inbound.record.packageName)
            ChatMemory.append("收到: " + data)
        } else {
            handleFilterAndReplicate(context, manager, scope, data, remoteUuid)
        }

        notificationCallbacks.forEach { callback ->
            try {
                callback.invoke(data)
            } catch (e: Exception) {
                Logger.e(TAG, "调用UI层回调失败: ${e.message}")
            }
        }
    }

    /**
     * 解析并落库远端通知。
     *
     * 解析、包名映射与落库统一由公共端 [InboundNotificationProcessor] 完成；
     * 本方法只补平台侧的内存态刷新（历史推送与设备列表扫描）。
     */
    private fun handleJsonLevel(
        context: Context,
        manager: DeviceConnectionManager,
        header: String?,
        decrypted: String,
        remoteUuid: String?,
    ): InboundNotificationProcessor.InboundResult? {
        if (remoteUuid == null) return null
        return try {
            val result =
                runBlocking {
                    InboundNotificationProcessor.process(decrypted, remoteUuid)
                }
            if (result != null) {
                NotificationRepository.notifyHistoryChanged(remoteUuid, context)
                NotificationRepository.scanDeviceList(context)
            }
            result
        } catch (e: Exception) {
            Logger.e(TAG, "存储远程通知失败: ${e.message}")
            null
        }
    }

    private fun handleFilterAndReplicate(
        context: Context,
        manager: DeviceConnectionManager,
        scope: CoroutineScope,
        decrypted: String,
        remoteUuid: String?,
    ) {
        val result = remoteNotificationFilter(decrypted, context)

        if (result.shouldShow) {
            val localIsLocked = PermissionHelper.isDeviceLocked(context)

            if (result.needsDelay && localIsLocked) {
                handleLockedScreenDelayed(context, scope, result)
                ChatMemory.append("收到: " + result.rawData)
            } else {
                scope.launch {
                    replicateNotification(context, result, null, startMonitoring = true)
                }

                if (remoteUuid != null) {
                    try {
                        val sourceDevice = manager.lookupDevice(remoteUuid)
                        if (sourceDevice != null) {
                            IconSyncManager.checkAndSyncIcon(
                                context,
                                result.mappedPkg,
                                manager,
                                sourceDevice,
                            )
                        }
                    } catch (e: Exception) {
                        Logger.e(TAG, "图标同步检查失败", e)
                    }
                }
            }
        } else {
            ChatMemory.append("收到: " + result.rawData)
        }
    }

    private fun handleLockedScreenDelayed(
        context: Context,
        scope: CoroutineScope,
        result: BackendRemoteFilter.FilterResult,
    ) {
        try {
            if (RemoteFilterPortRegistry.current?.enableDedup == true) {
                BackendRemoteFilter.addPlaceholder(result.title, result.text, result.mappedPkg, 15_000L)
            }
        } catch (_: Exception) {
        }

        scope.launch {
            try {
                val waitMs = 15_000L
                delay(waitMs.milliseconds)

                val localDevice = InboundNotificationProcessor.localDevice()
                val localList = NotificationRepository.getNotificationsByDevice(localDevice)

                val normalizedPendingTitle = normalizeTitle(result.title)
                val pendingText = result.text
                val duplicateFound =
                    localList.any { nr ->
                        try {
                            nr.device == localDevice && normalizeTitle(nr.title) == normalizedPendingTitle && (nr.text ?: "") == pendingText
                        } catch (_: Exception) {
                            false
                        }
                    }

                if (!duplicateFound) {
                    val placeholderStillExists =
                        try {
                            BackendRemoteFilter.isPlaceholderPresent(result.title, result.text, result.mappedPkg)
                        } catch (e: Exception) {
                            true
                        }

                    if (!placeholderStillExists) {
                        // 占位被移除，跳过复刻
                    } else {
                        try {
                            replicateNotification(context, result, null, startMonitoring = false)
                        } catch (e: Exception) {
                            Logger.e("智能去重", "锁屏延迟复刻执行复刻时发生错误", e)
                        } finally {
                            try {
                                BackendRemoteFilter.removePlaceholderMatching(result.title, result.text, result.mappedPkg)
                            } catch (_: Exception) {
                            }
                        }
                    }
                } else {
                    try {
                        BackendRemoteFilter.removePlaceholderMatching(result.title, result.text, result.mappedPkg)
                    } catch (_: Exception) {
                    }
                }
            } catch (e: Exception) {
                Logger.e("智能去重", "锁屏延迟复刻异常", e)
                try {
                    BackendRemoteFilter.removePlaceholderMatching(result.title, result.text, result.mappedPkg)
                } catch (_: Exception) {
                }
            }
        }
    }
}
