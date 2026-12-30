package com.xzyht.notifyrelay.core

import com.xzyht.notifyrelay.core.ffi.AppListResponse
import com.xzyht.notifyrelay.core.ffi.ChatPayload
import com.xzyht.notifyrelay.core.ffi.ClipboardReceived
import com.xzyht.notifyrelay.core.ffi.ClipboardSendOutcome
import com.xzyht.notifyrelay.core.ffi.Core
import com.xzyht.notifyrelay.core.ffi.CoreCallbacks
import com.xzyht.notifyrelay.core.ffi.DeviceEntry
import com.xzyht.notifyrelay.core.ffi.DeviceKey
import com.xzyht.notifyrelay.core.ffi.FileMeta
import com.xzyht.notifyrelay.core.ffi.FileOfferResult
import com.xzyht.notifyrelay.core.ffi.FileTransferEntry
import com.xzyht.notifyrelay.core.ffi.IconQuery
import com.xzyht.notifyrelay.core.ffi.IconRequest
import com.xzyht.notifyrelay.core.ffi.IconResponse
import com.xzyht.notifyrelay.core.ffi.KeyArchive
import com.xzyht.notifyrelay.core.ffi.LocalNotificationPayload
import com.xzyht.notifyrelay.core.ffi.MediaInbound
import com.xzyht.notifyrelay.core.ffi.MiPlayActionKind
import com.xzyht.notifyrelay.core.ffi.MiPlayFailure
import com.xzyht.notifyrelay.core.ffi.MiPlayReceiverConfig
import com.xzyht.notifyrelay.core.ffi.MiPlaySnapshot
import com.xzyht.notifyrelay.core.ffi.NotificationInbound
import com.xzyht.notifyrelay.core.ffi.PlaceholderEntry
import com.xzyht.notifyrelay.core.ffi.PresentedKey
import com.xzyht.notifyrelay.core.ffi.SuperIslandInbound
import com.xzyht.notifyrelay.core.ffi.WireMessage
import com.xzyht.notifyrelay.core.ffi.parseSuperislandInbound
import com.xzyht.notifyrelay.domain.feature.media.MiPlayDeviceInfo
import kotlinx.atomicfu.atomic
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import com.xzyht.notifyrelay.base.log.Logger as AppLogger

/**
 * Rust 核心门面。
 *
 * 全部能力经 UniFFI 生成的绑定调用（[Core]），上下文由 [Core] 单一持有，
 * 平台侧不再传递上下文句柄与发送队列句柄。
 *
 * 返回值为绑定层 record / enum；线协议报文由 Rust 序列化后以 [WireMessage] 交出，
 * 平台侧不拼接也不解析报文 JSON。
 */
object NativeCore {
    private const val TAG = "NativeCore"

    private val coreRef = atomic<Core?>(null)

    private val coreLock = SynchronizedObject()

    /** 当前核心实例；未创建时为 null。 */
    val core: Core?
        get() = coreRef.value

    var mediaProjection: PlatformMediaProjection? = null

    /** 发送队列是否已就绪（由 [startCore] 建立）。 */
    val senderQueueReady: Boolean
        get() = CoreWatchdog.track { coreRef.value?.isSenderQueueReady() ?: false }

    /** 创建核心实例；重复调用返回既有实例。返回是否已就绪。 */
    fun createContext(): Boolean {
        if (coreRef.value == null) {
            synchronized(coreLock) {
                if (coreRef.value == null) {
                    coreRef.value = Core()
                    CoreWatchdog.reset()
                }
            }
        }
        return coreRef.value != null
    }

    /** 绑定是否已初始化。 */
    fun isReady(): Boolean = coreRef.value != null

    /**
     * 请求关停核心实例。
     *
     * 直接调用绑定层：该接口只置位 Rust 侧原子信号，不参与核心锁，
     * 因此在核心调用卡死时依然可返回。恢复需重建实例，见 [createContext]。
     */
    fun requestShutdown() {
        coreRef.value?.requestShutdown()
    }

    /** 核心库 crate 版本（绑定链路自检用）。 */
    fun getCrateVersion(): String = coreRef.value?.crateVersion() ?: ""

    // ======== ECDH ========

    fun generateKeypair(): Boolean = guardedUnit { it.ecdhGenerateKeypair() }

    fun getPublicKey(): String? = guardedOrNull { it.ecdhGetPublicKey() }

    fun hasKeypair(): Boolean = guarded { it.ecdhHasKeypair() } ?: false

    fun migrateSharedSecret(
        deviceUuid: String,
        secret: ByteArray,
    ): Boolean = guarded { it.migrateSharedSecret(deviceUuid, secret) } ?: false

    fun removeDevice(deviceUuid: String): Boolean = guarded { it.removeDevice(deviceUuid) } ?: false

    // ======== State ========

    fun exportState(): KeyArchive? = guardedOrNull { it.exportState() }

    fun importState(archive: KeyArchive): Boolean = guarded { it.importState(archive) } ?: false

    fun encryptLocalState(
        plaintext: String,
        deviceUuid: String,
    ): String? = guardedOrNull { it.encryptLocalState(plaintext, deviceUuid) }

    fun decryptLocalState(
        encryptedB64: String,
        deviceUuid: String,
    ): String? = guardedOrNull { it.decryptLocalState(encryptedB64, deviceUuid) }

    /**
     * 本地状态反序列化聚合入口：解密与导入由 core 内部配对完成。
     *
     * @param encrypted true 表示 payload 为密文，false 表示明文状态 JSON
     * @return true 表示状态已导入
     */
    fun deserializeLocalState(
        payload: String,
        deviceUuid: String,
        encrypted: Boolean,
    ): Boolean = guarded { it.deserializeLocalState(payload, deviceUuid, encrypted) } ?: false

    fun exportDeviceKey(deviceUuid: String): DeviceKey? = guardedOrNull { it.exportDeviceKey(deviceUuid) }

    // ======== Persistence（Rust 私有库：uuid/密钥由 Rust 持有）=======

    fun getLocalUuid(): String? = CoreWatchdog.track { coreRef.value?.getLocalUuid() }

    fun renameDevice(
        deviceUuid: String,
        name: String,
    ): Boolean = guarded { it.renameDevice(deviceUuid, name) } ?: false

    // ======== Process ========

    fun periodicBroadcast(
        action: Int,
        uuid: String? = null,
        name: String? = null,
        battery: Int = -1,
        deviceType: String? = null,
    ): Int =
        coreRef.value?.periodicBroadcast(action, uuid ?: "", name ?: "", battery, deviceType ?: "")
            ?: -1

    // ======== Send functions ========

    fun sendHandshake(
        uuid: String,
        localIp: String,
        targetIp: String,
        battery: Int,
        deviceType: String,
    ): Int = coreRef.value?.sendHandshake(uuid, localIp, targetIp, battery, deviceType) ?: -1

    fun connectDevice(
        uuid: String,
        targetIp: String,
        battery: Int,
        deviceType: String,
    ): Int = coreRef.value?.connectDevice(uuid, targetIp, battery, deviceType) ?: -1

    fun sendPairingInit(
        localUuid: String,
        targetUuid: String,
        expectedCode: String,
        battery: Int,
        deviceType: String,
    ): Int =
        coreRef.value?.sendPairingInit(localUuid, targetUuid, expectedCode, battery, deviceType)
            ?: -1

    fun sendPairingResp(
        uuid: String,
        ltPub: String,
        pairingCode: String,
        ip: String,
        battery: Int,
        deviceType: String,
    ): Int = coreRef.value?.sendPairingResp(uuid, ltPub, pairingCode, ip, battery, deviceType) ?: -1

    fun sendAccept(
        uuid: String,
        ltPubKey: String,
        ip: String,
        battery: Int,
        deviceType: String,
    ) {
        coreRef.value?.sendAccept(uuid, ltPubKey, ip, battery, deviceType)
    }

    fun sendReject(uuid: String) {
        coreRef.value?.sendReject(uuid)
    }

    // ======== Pairing code management (Rust-generated) ========

    fun generatePairingCode(ttlSecs: Int = 300): String? = coreRef.value?.generatePairingCode(ttlSecs.toUInt())

    fun clearPairingCode() {
        coreRef.value?.clearPairingCode()
    }

    // ======== Utility functions ========

    fun computeFeatureId(
        superPkg: String,
        paramV2Raw: String,
        title: String,
        text: String,
        instanceId: String,
    ): String =
        com.xzyht.notifyrelay.core.ffi.computeFeatureId(
            superPkg,
            paramV2Raw,
            title,
            text,
            instanceId,
        )

    /** 解析超级岛入站报文；报文非 JSON 对象时为 null。 */
    fun parseSuperIslandInbound(
        deviceUuid: String,
        pkg: String,
        fullJson: String,
    ): SuperIslandInbound? = parseSuperislandInbound(deviceUuid, pkg, fullJson)

    /** 解析通知入站报文；报文非 JSON 对象时为 null。 */
    fun parseNotificationInbound(fullJson: String): NotificationInbound? =
        com.xzyht.notifyrelay.core.ffi
            .parseNotificationInbound(fullJson)

    /** 解析媒体入站报文；报文非 JSON 对象时为 null。 */
    fun parseMediaInbound(fullJson: String): MediaInbound? =
        com.xzyht.notifyrelay.core.ffi
            .parseMediaInbound(fullJson)

    // ======== Dedup engine ========

    /** 统一去重：action 0=check_and_pend / 1=mark_sent / 2=clear_pending / 3=cleanup。 */
    fun dedup(
        action: Int,
        dedupKey: String,
        arg1Ms: Long = 0L,
    ): Int = coreRef.value?.dedup(action, dedupKey, arg1Ms) ?: -1

    // ======== 入站内容去重（10s 窗口；键为「应用名 + 标题 + 正文」，TTL 由 core 持有）========

    fun contentDedup(
        action: Int,
        appName: String,
        title: String,
        text: String,
    ): Int = coreRef.value?.contentDedup(action, appName, title, text) ?: -1

    // ======== Text similarity & dedup ========

    fun shouldDeduplicate(
        newAppName: String,
        newTitle: String,
        newText: String,
        oldAppName: String,
        oldTitle: String,
        oldText: String,
    ): Boolean =
        com.xzyht.notifyrelay.core.ffi
            .shouldDeduplicate(newAppName, newTitle, newText, oldAppName, oldTitle, oldText)

    /**
     * 在一批候选中查找相似条目，返回首个命中的下标；全部不相似时返回 -1。
     *
     * 候选为扁平三元组序列：`[应用名, 标题, 正文, 应用名, 标题, 正文, ...]`。
     * 相比逐条调用 [shouldDeduplicate]，跨语言调用次数与候选数量解耦。
     */
    fun findSimilarCandidate(
        newAppName: String,
        newTitle: String,
        newText: String,
        candidates: List<String>,
    ): Int =
        com.xzyht.notifyrelay.core.ffi
            .findSimilarCandidate(newAppName, newTitle, newText, candidates)
            .toInt()

    // ======== 本机转发判定与报文构造（core 为唯一实现）=======

    /**
     * 本机通知是否应转发给对端；core 未就绪时返回 null，调用方按 fail-open 处理。
     *
     * 判定顺序：自身通知 → 启用条目命中 → 标题或正文为空。
     *
     * @param entries 启用条目的扁平序列 `[关键词, 包名, ...]`，由调用方一次性展开
     */
    fun shouldForwardLocalNotification(
        filterSelf: Boolean,
        filterNoTitleOrText: Boolean,
        packageName: String,
        appName: String,
        title: String,
        text: String,
        entries: List<String>,
    ): Boolean? {
        coreRef.value ?: return null
        return com.xzyht.notifyrelay.core.ffi.shouldForwardLocalNotification(
            filterSelf,
            filterNoTitleOrText,
            packageName,
            appName,
            title,
            text,
            entries,
        )
    }

    /**
     * 包名或应用名含自身标识即为自身通知。
     *
     * 纯字符串判定，不读 core 实例，因此没有未就绪分支。平台侧需要以同一口径做
     * 捷径判定时走本入口，不另存自身标识常量。
     */
    fun isSelfNotification(
        packageName: String,
        appName: String,
    ): Boolean =
        com.xzyht.notifyrelay.core.ffi
            .isSelfNotification(packageName, appName)

    /**
     * 通知历史记录键：时间 + 包名 + 来源设备。
     *
     * 纯字符串拼接，不读 core 实例，因此没有未就绪分支。
     */
    fun notificationRecordKey(
        time: Long,
        packageName: String,
        deviceUuid: String,
    ): String =
        com.xzyht.notifyrelay.core.ffi
            .notificationRecordKey(time, packageName, deviceUuid)

    /** 构造 `DATA_NOTIFICATION` 新增报文；报文头与字段顺序为对端解析契约。 */
    @Suppress("LongParameterList")
    fun buildLocalNotificationPayload(
        notificationKey: String,
        time: Long,
        packageName: String,
        appName: String,
        title: String,
        text: String,
        appIcon: String,
        isLocked: Boolean,
    ): WireMessage =
        com.xzyht.notifyrelay.core.ffi.buildLocalNotificationPayload(
            LocalNotificationPayload(
                notificationKey = notificationKey,
                time = time,
                packageName = packageName,
                appName = appName,
                title = title,
                text = text,
                appIcon = appIcon,
                isLocked = isLocked,
            ),
        )

    /** 构造聊天测试报文；五字段与顺序为对端解析契约。 */
    fun buildChatPayload(
        packageName: String,
        appName: String,
        title: String,
        text: String,
        time: Long,
    ): String =
        com.xzyht.notifyrelay.core.ffi
            .buildChatPayload(
                ChatPayload(
                    packageName = packageName,
                    appName = appName,
                    title = title,
                    text = text,
                    time = time,
                ),
            )

    /** 去掉形如 `(xxx)` 的首个串首括注前缀并 trim。 */
    fun normalizeNotificationTitle(title: String): String =
        com.xzyht.notifyrelay.core.ffi
            .normalizeNotificationTitle(title)

    // ======== 配对认证状态 ========

    /** 对端出示的长期公钥与已锁定公钥的关系。 */
    fun evaluatePresentedKey(
        deviceUuid: String,
        presentedKey: String,
    ): PresentedKey? = guardedOrNull { it.evaluatePresentedKey(deviceUuid, presentedKey) }

    /** 用长期密钥完成配对：派生共享密钥、写入认证状态并立即落库。 */
    fun completePairingWithLongTermKeys(
        deviceUuid: String,
        remoteLtPubKey: String,
        displayName: String,
        lastIp: String,
    ): Boolean =
        guarded {
            it.completePairingWithLongTermKeys(deviceUuid, remoteLtPubKey, displayName, lastIp)
        } ?: false

    // ======== 锁屏延迟复刻占位 ========

    /** 登记占位；`ttlMs` 非正时按默认存活时长。 */
    fun placeholderAdd(
        title: String,
        text: String,
        packageName: String,
        ttlMs: Long = 0L,
    ) {
        guarded { it.placeholderAdd(title, text, packageName, ttlMs) }
    }

    /**
     * 移除全部匹配占位，返回被移除的条目。
     *
     * 调用方按返回的标题写去重标记：占位与入参标题可能只在括注前缀上不同。
     */
    fun placeholderRemoveMatching(
        title: String,
        text: String,
        packageName: String,
    ): List<PlaceholderEntry> = guarded { it.placeholderRemoveMatching(title, text, packageName) } ?: emptyList()

    /** 是否存在匹配占位；顺带清理过期项。 */
    fun placeholderIsPresent(
        title: String,
        text: String,
        packageName: String,
    ): Boolean = guarded { it.placeholderIsPresent(title, text, packageName) } ?: false

    /** 清理过期占位。 */
    fun placeholderClearExpired() {
        guarded { it.placeholderClearExpired() }
    }

    /** 清空全部占位。 */
    fun placeholderClear() {
        guarded { it.placeholderClear() }
    }

    // ======== Filter ========

    /** 设置远端过滤配置（JSON）。返回 false 表示配置无法解析。 */
    fun setFilterConfig(configJson: String): Boolean = guarded { it.setFilterConfig(configJson) } ?: false

    fun mapLocalPackage(pkg: String): String? = guardedOrNull { it.mapLocalPackage(pkg) }

    /** 过滤模式判定：true 通过，false 被过滤。 */
    fun checkFilterMode(
        mappedPkg: String,
        title: String,
        text: String,
    ): Boolean = guarded { it.checkFilterMode(mappedPkg, title, text) } ?: true

    // ======== Network layer ========

    fun removeDeviceSession(uuid: String): Int = guarded { it.removeDeviceSession(uuid) } ?: -1

    // ======== 密码工具 ========

    fun derivePasswordHash(password: String): String =
        com.xzyht.notifyrelay.core.ffi
            .derivePasswordHash(password)

    fun generateRandomPassword(): String =
        com.xzyht.notifyrelay.core.ffi
            .generateRandomPassword()

    // ======== Heartbeat scheduler params (电量/名称变化) ========

    fun updateHeartbeatSchedulerParams(
        name: String,
        battery: Int,
        deviceType: String,
    ) = CoreWatchdog.trackUnit {
        coreRef.value?.updateHeartbeatSchedulerParams(name, battery, deviceType)
    }

    // ======== Device state snapshot ========

    fun getDeviceList(
        authedTimeoutMs: Long,
        unauthedTimeoutMs: Long,
    ): List<DeviceEntry> =
        CoreWatchdog.track { coreRef.value?.getDeviceList(authedTimeoutMs, unauthedTimeoutMs) }
            ?: emptyList()

    // ======== Sender queue ========

    /** 入队：header 规范化、通知类发送去重（仅 DATA_NOTIFICATION）与 ts 注入由 core 内部完成 */
    fun enqueueMessage(
        deviceUuid: String,
        header: String,
        plaintext: String,
    ): Int =
        CoreWatchdog.track {
            val c = coreRef.value ?: return@track -1
            if (!c.isSenderQueueReady()) return@track -1
            if (guarded { c.enqueueMessage(deviceUuid, header, plaintext) } == true) 1 else 0
        }

    // ======== Clipboard ========

    /**
     * 剪贴板内容变化入口。Rust 内部完成去重/防循环/频率限制/2MB 阈值判定并直接入队发送。
     *
     * core 未就绪时返回 null。
     */
    fun clipboardOnChanged(
        targets: List<String>,
        mime: String,
        content: String,
        nowMs: Long,
        force: Boolean,
    ): ClipboardSendOutcome? = guardedOrNull { it.clipboardOnChanged(targets, mime, content, nowMs, force) }

    /** 收到远程剪贴板报文入口。Rust 解析/归一化并登记防循环时间窗。 */
    fun clipboardOnReceived(
        payloadJson: String,
        nowMs: Long,
    ): ClipboardReceived? = guardedOrNull { it.clipboardOnReceived(payloadJson, nowMs) }

    // ======== 文件通道 ========

    /**
     * 发送一批文件。Rust 内部完成落盘空间预检、必要时归档、帧编码与分块服务。
     *
     * @param kind `clipboard` 或 `file`
     */
    fun fileSendOffer(
        targetUuid: String,
        kind: String,
        files: List<FileMeta>,
    ): FileOfferResult? = guardedOrNull { it.fileSendOffer(targetUuid, kind, files) }

    /** 取消一笔传输；核心未就绪时返回 false。 */
    fun fileCancel(xid: UInt): Boolean = coreRef.value?.fileCancel(xid) ?: false

    /** 进行中传输快照；核心未就绪时为空列表。 */
    fun fileSnapshot(): List<FileTransferEntry> = guarded { it.fileSnapshot() } ?: emptyList()

    // ======== App sync (app list & icons) ========

    /**
     * 图标请求。
     *
     * @param releasePending true 时先按同批包名解除旧登记（聚合入口），false 时保留进行中的登记
     */
    @Suppress("LongParameterList")
    fun appSyncRequestIcons(
        packages: List<String>,
        installed: List<String>,
        cached: List<String>,
        appDeviceMap: Map<String, List<String>>,
        sourceDeviceUuid: String,
        nowMs: Long,
        releasePending: Boolean,
    ): IconRequest? =
        guardedOrNull {
            it.appSyncRequestIcons(
                IconQuery(
                    packages = packages,
                    installed = installed,
                    cached = cached,
                    appDevice = appDeviceMap,
                    sourceDeviceUuid = sourceDeviceUuid,
                    nowMs = nowMs,
                ),
                releasePending,
            )
        }

    fun appSyncClearIconPending(packages: List<String>) {
        guarded { it.appSyncClearIconPending(packages) }
    }

    /** 解析图标响应报文。 */
    fun appSyncParseIconResponse(payload: String): IconResponse =
        com.xzyht.notifyrelay.core.ffi
            .appSyncParseIconResponse(payload)

    /** 构造应用列表请求报文。 */
    fun appSyncBuildApplistRequest(
        scope: String,
        nowMs: Long,
    ): WireMessage =
        com.xzyht.notifyrelay.core.ffi
            .appSyncBuildApplistRequest(scope, nowMs)

    /** 解析应用列表响应报文。 */
    fun appSyncParseApplistResponse(payload: String): AppListResponse =
        com.xzyht.notifyrelay.core.ffi
            .appSyncParseApplistResponse(payload)

    // ======== State merge (superisland / media) ========

    /** 推送超级岛全量状态；isQuery 为真表示响应状态查询。 */
    fun pushSuperislandState(
        deviceUuid: String,
        fullJson: String,
        isEnd: Boolean,
        isQuery: Boolean,
    ): Boolean = guarded { it.pushSuperislandState(deviceUuid, fullJson, isEnd, isQuery) } ?: false

    /** 推送媒体全量状态；isQuery 为真表示响应状态查询。 */
    fun pushMediaState(
        deviceUuid: String,
        fullJson: String,
        isEnd: Boolean,
        isQuery: Boolean,
    ): Boolean = guarded { it.pushMediaState(deviceUuid, fullJson, isEnd, isQuery) } ?: false

    // ======== Callbacks ========

    private var callbacksRef: CoreCallbacks? = null

    /** 注册全部回调（配对/数据/设备事件/状态查询/音频/日志）。 */
    fun setCallbacks(callbacks: CoreCallbacks) {
        callbacksRef = callbacks
        coreRef.value?.setCallbacks(callbacks)
    }

    // ======== Network change ========

    fun onNetworkChanged(localIp: String?) {
        coreRef.value?.onNetworkChanged(localIp ?: "")
    }

    // ======== Local IP ========

    fun getLocalIp(): String =
        com.xzyht.notifyrelay.core.ffi
            .getLocalIp()

    // ======== Discovery ========

    fun addKnownDevice(
        uuid: String,
        ip: String,
    ) {
        guarded { it.addKnownDevice(uuid, ip) }
    }

    fun removeKnownDevice(uuid: String) {
        guarded { it.removeKnownDevice(uuid) }
    }

    // ======== Reconnect ========

    fun reconnectAddTarget(
        uuid: String,
        ip: String,
    ) {
        guarded { it.reconnectAddTarget(uuid, ip) }
    }

    fun reconnectRemoveTarget(uuid: String) =
        CoreWatchdog.trackUnit {
            guarded { it.reconnectRemoveTarget(uuid) }
        }

    // ======== MiPlay 音频 ========

    fun miplaySnapshot(): MiPlaySnapshot? = coreRef.value?.miplaySnapshot()

    fun miplayStartDiscovery(): MiPlayFailure? {
        val core = coreRef.value ?: return miplayUnavailable()
        return core.miplayStartDiscovery()
    }

    fun miplayStopDiscovery() {
        coreRef.value?.miplayStopDiscovery()
    }

    fun miplaySendStart(deviceId: String): MiPlayFailure? {
        val core = coreRef.value ?: return miplayUnavailable()
        return core.miplaySendStart(deviceId)
    }

    fun miplaySendStartTarget(device: MiPlayDeviceInfo): MiPlayFailure? {
        val core = coreRef.value ?: return miplayUnavailable()
        return core.miplaySendStartTarget(device.toFfi())
    }

    fun miplaySendPushPcm(
        sampleRate: Int,
        channels: Int,
        pcm16Le: ByteArray,
    ): MiPlayFailure? {
        val core = coreRef.value ?: return miplayUnavailable()
        return core.miplaySendPushPcm(sampleRate.toUInt(), channels.toUShort(), pcm16Le)
    }

    fun miplaySendPause(): MiPlayFailure? {
        val core = coreRef.value ?: return miplayUnavailable()
        return core.miplaySendPause()
    }

    fun miplaySendResume(): MiPlayFailure? {
        val core = coreRef.value ?: return miplayUnavailable()
        return core.miplaySendResume()
    }

    fun miplaySendSetVolume(volume: Int): MiPlayFailure? {
        val core = coreRef.value ?: return miplayUnavailable()
        return core.miplaySendSetVolume(volume.coerceIn(0, 100).toUInt())
    }

    fun miplaySendStop() {
        coreRef.value?.miplaySendStop()
    }

    fun miplayReceiveStart(config: MiPlayReceiverConfig): MiPlayFailure? {
        val core = coreRef.value ?: return miplayUnavailable()
        return core.miplayReceiveStart(config)
    }

    fun miplayReceiveStop() {
        coreRef.value?.miplayReceiveStop()
    }

    fun miplayReceiveAction(
        action: MiPlayActionKind,
        positionMs: Long,
    ): MiPlayFailure? {
        val core = coreRef.value ?: return miplayUnavailable()
        return core.miplayReceiveAction(action, positionMs.coerceAtLeast(0L).toULong())
    }

    fun miplayReceiveSetVolume(percent: Int): MiPlayFailure? {
        val core = coreRef.value ?: return miplayUnavailable()
        return core.miplayReceiveSetVolume(percent.coerceIn(0, 100).toUInt())
    }

    fun miplayReceiveSuspendOutput() {
        coreRef.value?.miplayReceiveSuspendOutput()
    }

    fun miplayReceiveResumeOutput() {
        coreRef.value?.miplayReceiveResumeOutput()
    }

    private fun miplayUnavailable(): MiPlayFailure = MiPlayFailure("unavailable", "核心未就绪")

    // ======== Log callback ========

    /** 日志入口（由 [setCallbacks] 的实现转发）。 */
    fun dispatchLog(
        level: Int,
        msg: String,
    ) {
        // 原生桥以 `module=<target> <消息>` 输出；模块归属并入标签，消息保留原文
        val (tag, message) = splitModuleTag(msg)
        when (level) {
            1 -> AppLogger.e(tag, message)
            2 -> AppLogger.w(tag, message)
            3 -> AppLogger.i(tag, message)
            4 -> AppLogger.d(tag, message)
            5 -> AppLogger.v(tag, message)
            else -> AppLogger.d(tag, message)
        }
    }

    /** 解析 `module=<target> <消息>`；无模块前缀时标签为 `Rust`、消息原样返回。 */
    private fun splitModuleTag(msg: String): Pair<String, String> {
        if (!msg.startsWith("module=")) return "Rust" to msg
        val end = msg.indexOf(' ')
        if (end <= 0) return "Rust" to msg
        val module = msg.substring("module=".length, end).ifEmpty { "Rust" }
        val rest = msg.substring(end + 1).ifEmpty { msg }
        return module to rest
    }

    // ======== Version ========

    fun getGitHash(): String = coreRef.value?.gitHash() ?: ""

    // ======== Initialize core (统一启动 TCP、心跳、离线检测、发送队列、扫描、重连) ========

    fun startCore(
        uuid: String,
        name: String,
        battery: Int,
        deviceType: String,
        tcpPort: Short,
        heartbeatIntervalMs: Long = 2000,
        offlineTimeoutSec: Long = 12,
        offlineCheckIntervalMs: Long = 5000,
        reconnectIntervalSecs: Long = 10,
        reconnectMaxRetries: Int = 5,
        downloadDir: String = "",
        cacheDir: String = "",
        totalMemoryBytes: Long = 0L,
    ): Boolean {
        val c = coreRef.value ?: return false
        val queue =
            c.startCore(
                uuid,
                name,
                battery,
                deviceType,
                tcpPort.toUShort(),
                heartbeatIntervalMs.toULong(),
                offlineTimeoutSec,
                offlineCheckIntervalMs.toULong(),
                reconnectIntervalSecs.toULong(),
                reconnectMaxRetries.toUInt(),
                downloadDir,
                cacheDir,
                totalMemoryBytes.toULong(),
            )
        if (queue.toLong() == 0L) {
            AppLogger.e(TAG, "startCore 启动失败，返回句柄: $queue")
            return false
        }
        return true
    }

    // ======== 调用包装 ========

    /** 调用核心并捕获绑定层异常；失败返回 null。 */
    private inline fun <T> guardedOrNull(block: (Core) -> T?): T? {
        val c = coreRef.value ?: return null
        return runCatching { block(c) }
            .onFailure { AppLogger.e(TAG, "核心调用失败", it) }
            .getOrNull()
    }

    /** 调用核心并捕获绑定层异常；失败返回 null。 */
    private inline fun <T> guarded(block: (Core) -> T): T? = guardedOrNull(block)

    /** 调用无返回值的核心方法；失败返回 false。 */
    private inline fun guardedUnit(block: (Core) -> Unit): Boolean =
        guardedOrNull {
            block(it)
            true
        } ?: false
}
