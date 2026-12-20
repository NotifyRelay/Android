package com.xzyht.notifyrelay.feature.sync

import android.content.Context
import com.xzyht.notifyrelay.base.util.PermissionHelper
import com.xzyht.notifyrelay.core.device.appsync.ChatSendGateway
import com.xzyht.notifyrelay.core.device.appsync.InboundNotificationProcessor
import com.xzyht.notifyrelay.core.device.notification.LocalNotificationForwardGateway
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DeviceMessagePort

/**
 * 聊天与普通通知报文的构造与发送。
 *
 * 聊天报文经 [ChatSendGateway] 构造；普通通知经 [LocalNotificationForwardGateway] 转发，
 * 本对象只补 Android 侧的本机包名与锁屏状态。
 */
object MessageBuilder {
    /** 发送聊天测试消息；[context] 仅用于取本机包名。 */
    fun sendChatMessage(
        context: Context,
        message: String,
        deviceManager: DeviceMessagePort,
    ) = ChatSendGateway.sendChatMessage(context.packageName, message, deviceManager)

    /**
     * 发送普通通知转发消息。
     *
     * @param context 上下文（仅用于取锁屏状态）
     * @param packageName 应用包名（Android 侧即本地包名，无需反查）
     * @param appName 应用名称
     * @param title 通知标题
     * @param text 通知内容
     * @param time 通知时间
     * @param deviceManager 设备管理器
     * @param notificationKey 通知稳定标识键（NotificationListenerService 的 sbn.key）
     */
    suspend fun sendNotificationMessage(
        context: Context,
        packageName: String,
        appName: String?,
        title: String?,
        text: String?,
        time: Long,
        deviceManager: DeviceMessagePort,
        notificationKey: String? = null,
    ) {
        LocalNotificationForwardGateway.forward(
            notification =
                LocalNotificationForwardGateway.LocalNotification(
                    id = notificationKey ?: (time.toString() + packageName),
                    appName = appName ?: packageName,
                    rawPackage = packageName,
                    title = title ?: "",
                    text = text ?: "",
                    // Android 侧已带本地包名，且入站前已由通知库落库
                    resolvePackage = false,
                    isLocked = PermissionHelper.isDeviceLocked(context),
                    time = time,
                    notificationKey = notificationKey ?: ("local_" + time + packageName),
                ),
            deviceManager = deviceManager,
            persistLocally = false,
            // 通知库已按「时间 + 包名 + 本机」落库，检定需排除本条自身
            existingKey = InboundNotificationProcessor.buildKey(time, packageName, InboundNotificationProcessor.localDevice()),
        )
    }
}
