package com.xzyht.notifyrelay.desktop.device

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.core.NativeCore
import com.xzyht.notifyrelay.core.device.DeviceTargetRegistry
import com.xzyht.notifyrelay.core.device.ProtocolSender
import com.xzyht.notifyrelay.core.device.appsync.AppListSyncManagerCore
import com.xzyht.notifyrelay.core.device.service.callback.DeviceCallbackHost
import com.xzyht.notifyrelay.core.device.service.callback.RustCallbackInstaller
import com.xzyht.notifyrelay.core.device.service.callback.StateQueryPort
import com.xzyht.notifyrelay.core.device.service.pairing.PairingCoordinator
import com.xzyht.notifyrelay.core.device.service.state.DeviceSnapshotStore
import com.xzyht.notifyrelay.core.device.service.state.OnlineDeviceRecord
import com.xzyht.notifyrelay.core.device.service.state.OnlineDevicesCache
import com.xzyht.notifyrelay.desktop.platform.device.PowerStatusMonitor
import com.xzyht.notifyrelay.desktop.platform.file.DesktopFileSharePort
import com.xzyht.notifyrelay.desktop.platform.scrcpy.DesktopAdbAutoConnector
import com.xzyht.notifyrelay.desktop.platform.scrcpy.DesktopAdbDeviceResolver
import com.xzyht.notifyrelay.desktop.platform.scrcpy.DesktopAdbStatusTracker
import com.xzyht.notifyrelay.desktop.platform.scrcpy.DesktopScrcpyToolPaths
import com.xzyht.notifyrelay.domain.feature.device.model.AuthInfo
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceSnapshot
import com.xzyht.notifyrelay.domain.feature.device.model.PendingPairing
import com.xzyht.notifyrelay.domain.feature.device.service.callback.HandshakeRequestHandler
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DeviceAdminPort
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DeviceAuthTablePort
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DeviceMessagePort
import com.xzyht.notifyrelay.domain.feature.device.service.pairing.HandshakeWaiterRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Collections
import javax.swing.SwingUtilities
import kotlin.time.Duration.Companion.milliseconds

/**
 * 托盘镜像设备条目。
 *
 * @param record 在线设备记录，取自公共在线设备缓存
 * @param adbConnected 该设备当前是否已有 adb 连接
 */
data class MirrorDevice(
    val record: OnlineDeviceRecord,
    val adbConnected: Boolean,
)

/**
 * 桌面端设备管理。
 *
 * 只承载设备列表与配对：设备状态来自 Rust core 的快照，配对经 [PairingCoordinator] 完成。
 * 通知转发、音频中继等能力不属于设备列表范畴，桌面端不接入。
 */
class DesktopDeviceManager(
    private val localDisplayName: String = MachineName.resolve(),
) : DeviceAdminPort,
    DeviceAuthTablePort,
    DeviceCallbackHost,
    DeviceMessagePort {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val authenticatedDevices = mutableMapOf<String, AuthInfo>()
    private val rejectedDevices = mutableSetOf<String>()

    /** 在线设备缓存：随 core 快照落 Storage（键 online_devices_cache，SCRCPY 组）。 */
    private val onlineCache = OnlineDevicesCache()

    private val snapshotStore =
        DeviceSnapshotStore(
            scope = scope,
            localUuidProvider = { localUuid },
            defaultPort = DEFAULT_PORT,
            onlineDevicesCache = onlineCache,
            onSnapshotRefreshed = { projection ->
                syncAuthenticated(projection)
                autoRequestAppListForNewDevices(projection)
                onDevicesRefreshed(projection)
            },
        )

    private val targetRegistry = DeviceTargetRegistry { localUuid }

    private val pairingCoordinator =
        PairingCoordinator(
            registry = targetRegistry,
            snapshotStore = snapshotStore,
            authenticatedDeviceTable = authenticatedDevices,
            onAuthChanged = { snapshotStore.requestRefresh() },
        )

    override var handshakeRequestHandler: HandshakeRequestHandler? = null

    override val devices: StateFlow<Map<String, Pair<DeviceInfo, Boolean>>> get() = snapshotStore.devices

    override val localUuid: String
        get() = NativeCore.getLocalUuid() ?: ""

    override val localPublicKey: String
        get() = NativeCore.getPublicKey() ?: ""

    override var pendingPairing: PendingPairing?
        get() = pairingCoordinator.pendingPairing
        set(value) {
            pairingCoordinator.pendingPairing = value
        }

    override fun cancelPendingPairing() = pairingCoordinator.cancelPendingPairing()

    override fun getAuthenticatedDevices(): Map<String, AuthInfo> = synchronized(authenticatedDevices) { authenticatedDevices.toMap() }

    override fun authenticatedSnapshot(): Map<String, AuthInfo> = getAuthenticatedDevices()

    override fun getPairedDeviceUuids(): Set<String> = synchronized(authenticatedDevices) { authenticatedDevices.keys.toSet() }

    /** 当前已知的远端设备 UUID（供通知历史的设备维度使用）。 */
    fun knownDeviceUuids(): List<String> = getPairedDeviceUuids().sorted()

    /**
     * 可投屏设备：在线且非 PC 的安卓设备，附带 adb 连接状态。
     *
     * 设备集合取 [OnlineDevicesCache.mirrorTargets]，与安卓长按快捷菜单同源；
     * adb 连接状态取 [DesktopAdbStatusTracker.pairedStatus]，未连接的设备仍然列出，由界面决定置灰。
     */
    fun mirrorDevices(): List<MirrorDevice> {
        val adbConnected = DesktopAdbStatusTracker.pairedStatus()
        return onlineCache
            .mirrorTargets()
            .map { record ->
                MirrorDevice(
                    record = record,
                    adbConnected = adbConnected[record.uuid] == true,
                )
            }
    }

    /**
     * 尝试为设备建立 adb 连接。
     *
     * 仅在设备尚未连接时调用；建联结果异步回落到下一轮 [mirrorDevices] 快照。
     *
     * @param deviceUuid 设备标识
     * @param deviceIp 设备地址
     */
    fun connectAdbFor(
        deviceUuid: String,
        deviceIp: String,
    ) {
        DesktopAdbDeviceResolver.ensureWireless(
            adbPath = DesktopScrcpyToolPaths.adbPath(),
            deviceUuid = deviceUuid,
            host = deviceIp,
            tcpipEnabled = true,
        )
        snapshotStore.requestRefresh()
    }

    /** 已自动请求过应用列表的设备，避免重复触发。 */
    private val autoRequestedDevices = Collections.synchronizedSet(mutableSetOf<String>())

    override fun getAuthenticatedOnlineCount(): Int = snapshotStore.onlinePairedUuids().size

    override fun getAuthenticatedOnlineDevices(): List<DeviceInfo> = snapshotStore.onlinePairedAddressableSnapshots().mapNotNull { snap -> snapshotStore.currentInfo(snap.uuid) }

    override fun resolveDeviceInfo(
        uuid: String,
        fallbackIp: String?,
        fallbackPort: Int,
    ): DeviceInfo? = snapshotStore.currentInfo(uuid)

    override fun getRejectedDevices(): Set<String> = synchronized(rejectedDevices) { rejectedDevices.toSet() }

    override fun restoreRejectedDevices(uuids: Collection<String>): Set<String> =
        synchronized(rejectedDevices) {
            rejectedDevices.removeAll(uuids.toSet())
            rejectedDevices.toSet()
        }

    override suspend fun removeAuthenticatedDevice(
        uuid: String,
        deleteHistory: Boolean,
    ): Boolean {
        val removed = NativeCore.removeDevice(uuid)
        if (removed) {
            synchronized(authenticatedDevices) { authenticatedDevices.remove(uuid) }
            targetRegistry.removeAllTargets(uuid)
            snapshotStore.requestRefresh()
        }
        return removed
    }

    override fun triggerDeviceListRefresh() = snapshotStore.requestRefresh()

    /**
     * 按设备 UUID 取其当前 IP；取不到时返回 null。
     *
     * 供 adb 自动无线连接寻址：与 Windows 端从 Session / RemoteIpAddress / IpAddresses
     * 三个来源取 IP 同口径，桌面端以 core 快照里的 IP 为唯一来源。
     */
    fun ipOf(uuid: String): String? = snapshotStore.currentInfo(uuid)?.ip?.takeIf { it.isNotBlank() }

    // ==================== DeviceCallbackHost 实现（供 Rust 回调处理器使用） ====================

    override val callbackScope: CoroutineScope
        get() = scope

    override fun localDisplayName(): String = localDisplayName

    override fun resolveDevice(uuid: String): DeviceInfo? = snapshotStore.currentInfo(uuid)

    override fun deviceInfoOf(uuid: String): DeviceInfo? = snapshotStore.currentInfo(uuid)

    override fun saveAuthedDevices() {
        // 认证表以 core 快照为真源：请求刷新后由 onSnapshotRefreshed 重建
        snapshotStore.requestRefresh()
    }

    override fun registerReconnectTarget(
        uuid: String,
        ip: String,
    ) = targetRegistry.registerReconnectTarget(uuid, ip)

    override fun registerKnownDevice(
        uuid: String,
        ip: String,
    ) = targetRegistry.registerKnownDevice(uuid, ip)

    override fun completePairingWithLongTermKeys(
        uuid: String,
        remoteLtPubKey: String,
        displayName: String,
        lastIp: String?,
    ): Boolean = pairingCoordinator.completeWithLongTermKeys(uuid, remoteLtPubKey, displayName, lastIp)

    override fun sendAccept(deviceType: String) {
        if (!NativeCore.isReady()) return
        NativeCore.sendAccept(localUuid, localPublicKey, NativeCore.getLocalIp().ifEmpty { "0.0.0.0" }, PowerStatusMonitor.signedPercent(), deviceType)
    }

    override fun sendReject() {
        if (!NativeCore.isReady()) return
        NativeCore.sendReject(localUuid)
    }

    override fun sendDataMessage(
        target: DeviceInfo,
        header: String,
        plaintext: String,
    ) {
        val result = ProtocolSender.sendEncrypted(this, target, header, plaintext)
        if (result != ProtocolSender.EnqueueResult.SUCCESS && result != ProtocolSender.EnqueueResult.DEDUPED) {
            Logger.w(TAG, "入队失败: header=" + header + ", device=" + target.displayName + ", result=" + result)
        }
    }

    /** 状态查询端口：桌面端无超级岛/媒体会话，统一回 1（存在无变更）保活。 */
    private val stateQueryPort =
        object : StateQueryPort {
            override fun handle(
                remoteUuid: String,
                featureId: String,
                isMedia: Boolean,
            ): Int = 1

            override fun removeKey(
                remoteUuid: String,
                featureId: String,
            ) = Unit

            override fun removeKeysForDevice(remoteUuid: String) = Unit
        }

    override val stateQueryResponder: StateQueryPort get() = stateQueryPort

    override val rejectedDeviceIds: MutableSet<String> get() = rejectedDevices

    // 协议不兼容设备集合：由 Rust 配对回调写入、由 PairedDeviceRemover 直接移除，
    // 故须为同步集合——其包装对象同时是 PairingCallbackHandler 的同步监视器。
    override val incompatibleDeviceIds: MutableSet<String> =
        Collections.synchronizedSet(mutableSetOf())

    override val authenticatedDeviceTable: MutableMap<String, AuthInfo> get() = authenticatedDevices

    override val handshakeWaiters = HandshakeWaiterRegistry()

    private val notificationCallbacks = mutableSetOf<(String) -> Unit>()

    override val notificationDataReceivedCallbacks: Collection<(String) -> Unit>
        get() = synchronized(notificationCallbacks) { notificationCallbacks.toList() }

    /** 登记入站通知回调（聊天端口与本表共用同一集合）。 */
    internal fun registerNotificationDataCallback(callback: (String) -> Unit) {
        synchronized(notificationCallbacks) { notificationCallbacks.add(callback) }
    }

    /** 注销入站通知回调。 */
    internal fun unregisterNotificationDataCallback(callback: (String) -> Unit) {
        synchronized(notificationCallbacks) { notificationCallbacks.remove(callback) }
    }

    /**
     * 广播一条入站通知报文；单个回调异常不影响其余回调。
     *
     * 回调订阅方是 Compose 界面（聊天测试页），写入的是快照状态，
     * 而本方法运行在 Rust/JNA 回调线程，故统一投递到事件派发线程执行。
     */
    internal fun dispatchNotification(payload: String) {
        val callbacks = synchronized(notificationCallbacks) { notificationCallbacks.toList() }
        if (callbacks.isEmpty()) return
        SwingUtilities.invokeLater {
            for (callback in callbacks) {
                runCatching { callback(payload) }
                    .onFailure { Logger.w(TAG, "通知回调失败", it) }
            }
        }
    }

    /** 启动 core 并开始设备发现。 */
    fun start() {
        // 注册核心回调：设备发现/连接事件需要它们才能刷新列表，core 日志也经此输出
        RustCallbackInstaller
            .install(
                this,
                dataPort =
                    DesktopDataMessagePort(
                        this,
                        this,
                        DesktopInboundNotificationHandler(this),
                    ),
            )

        if (!NativeCore.isReady() && !NativeCore.createContext()) {
            Logger.e(TAG, "Rust core 上下文创建失败，设备功能不可用")
            return
        }
        if (!NativeCore.hasKeypair()) {
            NativeCore.generateKeypair()
        }
        val uuid = NativeCore.getLocalUuid()
        val pubkey = NativeCore.getPublicKey()
        if (uuid.isNullOrBlank() || pubkey.isNullOrBlank()) {
            Logger.e(TAG, "本机身份不可用，跳过 core 启动")
            return
        }
        // core 以符号区分充电/放电：正=充电、负=放电
        val battery = PowerStatusMonitor.signedPercent()
        // 文件通道目录与内存预算随 start_core 一次性注入
        val downloadDir =
            DesktopFileSharePort
                .downloadDir()
        val cacheDir =
            DesktopFileSharePort
                .cacheDir()
        val started =
            NativeCore.startCore(
                uuid = uuid,
                name = localDisplayName,
                battery = battery,
                deviceType = "pc",
                tcpPort = DEFAULT_PORT.toShort(),
                downloadDir = downloadDir.absolutePath,
                cacheDir = cacheDir.absolutePath,
                totalMemoryBytes = Runtime.getRuntime().maxMemory(),
            )
        Logger.i(TAG, "core 启动: " + started + ", uuid=" + uuid)

        // 启动周期性广播，设备发现依赖它；action=1 开始、0 停止
        val broadcast = NativeCore.periodicBroadcast(1, uuid, localDisplayName, battery, "pc")
        Logger.i(TAG, "广播已启动: " + broadcast)
        startPowerMonitor()
        snapshotStore.requestRefresh()
    }

    /**
     * 注册电源状态变化监听：电量或充电状态变化时更新 core 心跳调度器参数，
     * 使心跳报文携带实时带符号电量（正=充电、负=放电）。
     *
     * 与 Windows 端 `SystemInfoService.BatteryChanged` → `UpdateHeartbeatSchedulerParams` 同一条路径。
     */
    private fun startPowerMonitor() {
        PowerStatusMonitor.start { snapshot ->
            if (!NativeCore.isReady()) return@start
            val signed = if (snapshot.charging) snapshot.percent else -snapshot.percent
            NativeCore.updateHeartbeatSchedulerParams(localDisplayName, signed, "pc")
        }
    }

    /** 注销电源状态监听。 */
    fun stopPowerMonitor() = PowerStatusMonitor.stop()

    /**
     * 对新上线的已配对设备自动请求应用列表。
     *
     * 与 Windows `NetworkService.DelayedRequestAppList` 同口径：延迟 3 秒，
     * 等连接与握手稳定后再发请求，避免与握手竞争；每台设备只自动触发一次。
     */
    private fun autoRequestAppListForNewDevices(projection: Map<String, DeviceSnapshot>) {
        if (!NativeCore.isReady()) return
        val online =
            projection.values
                .filter { it.paired }
                .map { it.uuid }
        for (uuid in online) {
            if (uuid == localUuid) continue
            if (!autoRequestedDevices.add(uuid)) continue
            scope.launch {
                delay(AUTO_APP_LIST_DELAY_MS.milliseconds)
                val deviceInfo = snapshotStore.currentInfo(uuid) ?: return@launch
                AppListSyncManagerCore.requestAppList(this@DesktopDeviceManager, deviceInfo)
                Logger.i(TAG, "已自动触发应用列表请求: " + deviceInfo.displayName)
            }
        }
        // 已不在线的设备允许下次重新触发
        autoRequestedDevices.retainAll(online.toSet())
    }

    /**
     * 设备快照刷新后驱动 adb 侧动作。
     *
     * 与 Windows 端 `NetworkService.HandleHandshakeAsync` 同口径：设备建立连接（含重连）
     * 时按该设备配置尝试建立无线 adb。每台设备只在「本次上线」时触发一次，
     * 离线后重新上线允许再次触发。
     */
    private fun onDevicesRefreshed(projection: Map<String, DeviceSnapshot>) {
        val online =
            projection.values
                .filter { it.paired }
                .map { it.uuid }
                .filter { it != localUuid }
                .toSet()
        for (uuid in online) {
            if (!adbHandshakeTriggered.add(uuid)) continue
            DesktopAdbAutoConnector.onDeviceConnected(uuid)
        }
        // 已不在线的设备允许下次上线重新触发
        adbHandshakeTriggered.retainAll(online)
    }

    /** 已由握手路径触发过无线 adb 的设备，避免每次快照刷新重复触发。 */
    private val adbHandshakeTriggered = Collections.synchronizedSet(mutableSetOf<String>())

    /** 从快照投影同步已认证设备表。 */
    private fun syncAuthenticated(projection: Map<String, DeviceSnapshot>) {
        synchronized(authenticatedDevices) {
            authenticatedDevices.clear()
            projection.values
                .filter { it.paired }
                .forEach { snap ->
                    authenticatedDevices[snap.uuid] =
                        AuthInfo(
                            publicKey = "",
                            sharedSecret = "",
                            isAccepted = true,
                            displayName = snap.name,
                            lastIp = snap.ip,
                            lastPort = snap.port,
                            deviceType = snap.deviceType,
                        )
                }
        }
    }

    private companion object {
        const val TAG = "DesktopDevice"
        const val DEFAULT_PORT = 23333

        /** 自动请求应用列表前的等待时间，等连接稳定（与 Windows 同值）。 */
        const val AUTO_APP_LIST_DELAY_MS = 3_000L
    }
}
