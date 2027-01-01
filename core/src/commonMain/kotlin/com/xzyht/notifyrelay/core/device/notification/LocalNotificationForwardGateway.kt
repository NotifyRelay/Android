package com.xzyht.notifyrelay.core.device.notification

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.core.NativeCore
import com.xzyht.notifyrelay.core.device.SendGateway
import com.xzyht.notifyrelay.core.device.appsync.InboundNotificationProcessor
import com.xzyht.notifyrelay.core.ffi.WireMessage
import com.xzyht.notifyrelay.data.database.entity.NotificationRecordEntity
import com.xzyht.notifyrelay.data.database.repository.DatabaseRepository
import com.xzyht.notifyrelay.data.filter.LocalFilterRepository
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DeviceAuthTablePort
import com.xzyht.notifyrelay.domain.feature.notification.filter.LocalForwardPortRegistry
import com.xzyht.notifyrelay.domain.feature.notification.filter.toCoreEntries
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 本机通知转发网关（平台无关，两平台共用）。
 *
 * 平台侧负责采集本机通知并给出「应用名 / 原始标识 / 标题 / 内容」，本网关统一负责：
 * 1. **过滤**：经 core 的 `shouldForwardLocalNotification` 判定是否转发；
 * 2. **匹配应用包名**：按 [LocalNotification.resolvePackage] 决定是否用应用显示名反查已同步的远端应用列表；
 * 3. **构造**：由 core 组装 `DATA_NOTIFICATION` 明文字段与顺序；
 * 4. **广播**：发往全部已认证设备；可选按本机标识落库。
 *
 * 判定、记录键与报文构造的唯一实现在 Rust core；本类只保留需要平台资源的编排
 * （数据库读写、设备端口、已认证设备集合）。
 *
 * 两平台差异全部经参数显式表达，不在此处分支：
 * - Android 侧通知已带包名，故不反查；且入站前已由通知库落库，故不重复落库。
 * - Windows 侧应用标识为 AUMID，需要按应用名反查安卓包名；采集层无独立落库，需本网关落库。
 *
 * 范围约束：本网关**只发送新增通知**。本应用不是镜像通知，不承担撤回语义，
 * 不发起任何非用户触发的移除操作。
 */
object LocalNotificationForwardGateway {
    private const val TAG = "LocalNotification"

    private val json = Json { encodeDefaults = false }

    /** 本机通知的平台无关视图。 */
    data class LocalNotification(
        /** 平台侧通知标识（Android 为通知键，Windows 为系统通知 id）。 */
        val id: String,
        /** 应用显示名。 */
        val appName: String,
        /** 平台侧原始标识：Android 为包名，Windows 为 AUMID 或包族名。 */
        val rawPackage: String,
        val title: String,
        val text: String,
        /** 是否按 [appName] 反查远端包名；Android 已带包名时为 false。 */
        val resolvePackage: Boolean = false,
        /** 应用图标 base64；为空时不写入报文。 */
        val appIcon: String = "",
        /** 采集时设备是否锁屏。 */
        val isLocked: Boolean = false,
        val time: Long = System.currentTimeMillis(),
        /** 报文中的通知键；默认与 Windows 的 `local_<id>` 同构。 */
        val notificationKey: String = "local_" + id,
    )

    /**
     * 用应用显示名反查已同步应用的包名。
     *
     * 应用名精确匹配，取不到时返回 null（调用方回落到原始标识）。
     */
    suspend fun resolvePackageName(appName: String): String? {
        if (appName.isBlank()) return null
        return runCatching {
            DatabaseRepository
                .getInstance()
                .appDao
                .getByAppName(appName)
                ?.packageName
        }.getOrNull()
            ?.takeIf { it.isNotBlank() }
    }

    /**
     * 转发一条本机通知：过滤 → （可选）匹配包名 → 已入库检定 → 构造 → （可选）落库 → 广播。
     *
     * 已入库检定为重复时整条终止：不落库、不广播、不上屏。
     *
     * @param notification 采集结果
     * @param deviceManager 设备端口（取已认证设备）
     * @param persistLocally 是否以本机标识写入通知历史；平台已自行落库时传 false
     * @param existingKey 平台已落库时本条记录的键，用于检定排除自身
     * @return 是否已落库并广播；被过滤或与库中记录重复时为 false
     */
    suspend fun forward(
        notification: LocalNotification,
        deviceManager: DeviceAuthTablePort,
        persistLocally: Boolean = false,
        existingKey: String? = null,
    ): Boolean {
        // 过滤用原始标识：与 Windows 一致（判定收到的是采集到的标识而非解析结果）
        if (!shouldForward(notification)) {
            Logger.d(TAG, "本机通知被过滤: " + notification.appName)
            return false
        }

        val packageName =
            if (notification.resolvePackage) {
                resolvePackageName(notification.appName) ?: notification.rawPackage
            } else {
                notification.rawPackage
            }

        // 已入库检定：与本机维度的历史记录比对，命中则整条终止
        if (isAlreadyStored(packageName, notification.appName, notification.title, notification.text, existingKey)) {
            Logger.d(TAG, "本机通知与本机历史重复，不落库不转发: " + notification.appName)
            return false
        }
        InboundNotificationProcessor.markContentSeen(notification.appName, notification.title, notification.text)

        val message = buildNewPayload(notification, packageName) ?: return false
        if (persistLocally) persist(message.payload)
        broadcast(message, deviceManager)
        Logger.i(TAG, "已转发本机通知: " + notification.appName + " → " + packageName)
        return true
    }

    /**
     * 经 core 判定是否转发；core 未就绪时放行（fail-open），与过滤配置的既有口径一致。
     */
    private suspend fun shouldForward(notification: LocalNotification): Boolean {
        val port = LocalForwardPortRegistry.current ?: return true
        val entries = LocalFilterRepository.enabledEntries().toCoreEntries()
        return port.shouldForward(
            filterSelf = LocalFilterRepository.filterSelf,
            filterNoTitleOrText = LocalFilterRepository.filterNoTitleOrText,
            packageName = notification.rawPackage,
            appName = notification.appName,
            title = notification.title,
            text = notification.text,
            entries = entries,
        ) ?: true
    }

    /**
     * 是否与本机历史记录重复。
     *
     * 判定复用公共入站处理器的 [InboundNotificationProcessor.isDuplicate]，
     * 比对范围限定为本机维度（[InboundNotificationProcessor.localDevice]）。
     */
    private suspend fun isAlreadyStored(
        packageName: String,
        appName: String,
        title: String,
        text: String,
        excludeKey: String?,
    ): Boolean =
        runCatching {
            InboundNotificationProcessor.isDuplicate(
                packageName = packageName,
                appName = appName,
                title = title,
                text = text,
                scopeDeviceUuid = InboundNotificationProcessor.localDevice(),
                excludeKey = excludeKey,
            )
        }.getOrDefault(false)

    /** 由 core 组装新增通知报文；core 未就绪时返回 null（不发送）。 */
    private fun buildNewPayload(
        notification: LocalNotification,
        packageName: String,
    ): WireMessage? =
        runCatching {
            NativeCore.buildLocalNotificationPayload(
                notificationKey = notification.notificationKey,
                time = notification.time,
                packageName = packageName,
                appName = notification.appName,
                title = notification.title,
                text = notification.text,
                appIcon = notification.appIcon,
                isLocked = notification.isLocked,
            )
        }.getOrNull()

    /**
     * 以本机标识写入通知历史。
     *
     * 记录键与裁剪上限复用入站处理器的公共实现，保证本机与远端通知同构。
     */
    private suspend fun persist(raw: String) {
        runCatching {
            val root = json.parseToJsonElement(raw) as? JsonObject ?: return@runCatching
            val time = root.stringOrEmpty("time").toLongOrNull() ?: System.currentTimeMillis()
            val packageName = root.stringOrEmpty("packageName")
            val localDevice = InboundNotificationProcessor.localDevice()
            val repository = DatabaseRepository.getInstance().notificationRepository
            val groupPackage = repository.resolveGroupPackage(packageName)
            val record =
                NotificationRecordEntity(
                    key = InboundNotificationProcessor.buildKey(time, packageName, localDevice),
                    deviceUuid = localDevice,
                    packageName = packageName,
                    groupPackage = groupPackage,
                    appName = root.stringOrEmpty("appName").takeIf { it.isNotEmpty() },
                    title = root.stringOrEmpty("title"),
                    text = root.stringOrEmpty("text"),
                    time = time,
                )
            repository.saveNotificationWithLimit(record, InboundNotificationProcessor.MAX_COUNT_PER_PACKAGE)
        }.onFailure { Logger.w(TAG, "本机通知落库失败", it) }
    }

    /** 广播到全部已认证设备。 */
    private fun broadcast(
        message: WireMessage,
        deviceManager: DeviceAuthTablePort,
    ) {
        val devices = SendGateway.getAuthenticatedDevices(deviceManager)
        if (devices.isEmpty()) {
            Logger.w(TAG, "没有已认证的设备")
            return
        }
        devices.forEach { device ->
            if (!SendGateway.enqueue(device, message.header, message.payload, deviceManager, "本机通知")) {
                Logger.w(TAG, "本机通知入队失败: " + device.displayName)
            }
        }
    }

    /** 读取 JSON 字符串字段。 */
    private fun JsonObject.stringOrEmpty(field: String): String = (this[field] as? JsonPrimitive)?.content.orEmpty()
}
