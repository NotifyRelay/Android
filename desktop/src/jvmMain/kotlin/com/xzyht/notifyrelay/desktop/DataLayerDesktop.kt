package com.xzyht.notifyrelay.desktop

import com.xzyht.notifyrelay.core.NativeCore
import com.xzyht.notifyrelay.core.device.appsync.IconCodecPortRegistry
import com.xzyht.notifyrelay.core.device.filter.LocalForwardBridge
import com.xzyht.notifyrelay.core.device.filter.NativeFilterBridge
import com.xzyht.notifyrelay.core.device.service.callback.DeviceCallbackHost
import com.xzyht.notifyrelay.core.device.transfer.FileTransferEventListenerRegistry
import com.xzyht.notifyrelay.data.AppPreferences
import com.xzyht.notifyrelay.data.LegacyAppConfigReader
import com.xzyht.notifyrelay.data.database.AppDatabaseJvmFactory
import com.xzyht.notifyrelay.data.database.repository.DatabaseRepository
import com.xzyht.notifyrelay.data.filter.LocalFilterRepository
import com.xzyht.notifyrelay.data.filter.RemoteFilterRepository
import com.xzyht.notifyrelay.data.prefBoolean
import com.xzyht.notifyrelay.data.prefInt
import com.xzyht.notifyrelay.desktop.device.DesktopDeviceManager
import com.xzyht.notifyrelay.desktop.device.DesktopLocalNotificationRelay
import com.xzyht.notifyrelay.desktop.overlay.DesktopOverlayStore
import com.xzyht.notifyrelay.desktop.platform.DesktopAudioRelayPort
import com.xzyht.notifyrelay.desktop.platform.DesktopFormFactorPort
import com.xzyht.notifyrelay.desktop.platform.DesktopInstalledPackagesPort
import com.xzyht.notifyrelay.desktop.platform.DesktopMiPlayAudioPort
import com.xzyht.notifyrelay.desktop.platform.DesktopSuperIslandConfigPort
import com.xzyht.notifyrelay.desktop.platform.appslist.DesktopAppIconPort
import com.xzyht.notifyrelay.desktop.platform.appslist.DesktopIconCodecPort
import com.xzyht.notifyrelay.desktop.platform.appslist.DesktopLocalAppsPort
import com.xzyht.notifyrelay.desktop.platform.appslist.DesktopPinnedAppsPort
import com.xzyht.notifyrelay.desktop.platform.appslist.DesktopRemoteAppsPort
import com.xzyht.notifyrelay.desktop.platform.clipboard.DesktopClipboardSyncPort
import com.xzyht.notifyrelay.desktop.platform.file.DesktopFileSharePort
import com.xzyht.notifyrelay.desktop.platform.media.DesktopMediaControlPort
import com.xzyht.notifyrelay.desktop.platform.media.DesktopSystemMediaControl
import com.xzyht.notifyrelay.desktop.platform.notification.DesktopHistoryPort
import com.xzyht.notifyrelay.desktop.platform.superisland.DesktopSuperIslandHistoryPort
import com.xzyht.notifyrelay.domain.feature.appslist.InstalledPackagesPortRegistry
import com.xzyht.notifyrelay.domain.feature.appslist.RemoteAppsPortRegistry
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DeviceMessagePort
import com.xzyht.notifyrelay.domain.feature.media.AudioRelayPortRegistry
import com.xzyht.notifyrelay.domain.feature.media.MediaControlPortRegistry
import com.xzyht.notifyrelay.domain.feature.media.MiPlayAudioPortRegistry
import com.xzyht.notifyrelay.domain.feature.notification.filter.LocalFilterPortRegistry
import com.xzyht.notifyrelay.domain.feature.notification.filter.LocalForwardPortRegistry
import com.xzyht.notifyrelay.domain.feature.notification.filter.NativeFilterPortRegistry
import com.xzyht.notifyrelay.domain.feature.notification.filter.RemoteFilterPortRegistry
import com.xzyht.notifyrelay.domain.feature.notification.history.NotificationHistoryPortRegistry
import com.xzyht.notifyrelay.domain.feature.notification.history.SuperIslandHistoryPortRegistry
import com.xzyht.notifyrelay.domain.feature.notification.superisland.SuperIslandConfigPortRegistry
import com.xzyht.notifyrelay.domain.platform.FormFactorPortRegistry
import com.xzyht.notifyrelay.shared.feature.appslist.AppIconPortRegistry
import com.xzyht.notifyrelay.shared.feature.appslist.LocalAppsPortRegistry
import com.xzyht.notifyrelay.shared.feature.appslist.PinnedAppsPortRegistry
import com.xzyht.notifyrelay.shared.ui.common.runtime.DebugFlags
import com.xzyht.notifyrelay.shared.ui.pages.about.loadLogLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/**
 * 桌面端数据层初始化。
 *
 * 数据库文件放在用户目录下的 .notifyrelay 文件夹；
 * 初始化时把数据层能力注册到公共端端口，无数据源的端口给出中性实现。
 */
object DataLayerDesktop {
    @Volatile
    private var initialized = false

    /** 数据库文件路径。 */
    fun databasePath(): String {
        val dir = File(System.getProperty("user.home"), ".notifyrelay")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "notify_relay.db").absolutePath
    }

    /** 通知历史的设备列表来源，由 [registerDeviceManager] 注入；默认为仅本机。 */
    @Volatile
    private var knownDevices: () -> List<String> = { emptyList() }

    /** 设备消息端口来源，供应用列表与图标的请求链路使用。 */
    @Volatile
    private var deviceMessagePort: () -> DeviceMessagePort? = { null }

    /** 在线已认证设备来源，供剪贴板同步取发送目标。 */
    @Volatile
    private var onlineDevices: () -> List<DeviceInfo> = { emptyList() }

    /** 设备回调宿主来源，供需要主动发报文的端口（音频中继）使用。 */
    @Volatile
    private var deviceCallbackHost: () -> DeviceCallbackHost? = { null }

    /** 剪贴板同步端口实例，由入口启动与释放。 */
    @Volatile
    var clipboardSync: DesktopClipboardSyncPort? = null
        private set

    /** 文件通道端口实例，由入口创建并登记为 core 事件监听。 */
    @Volatile
    var fileShare: DesktopFileSharePort? = null
        private set

    /** 叠加层数据观察作用域（媒体会话等）。 */
    private val overlayScope =
        CoroutineScope(
            SupervisorJob() + Dispatchers.IO,
        )

    /** 媒体会话 → 叠加层的观察任务。 */
    private var overlayMediaObserver: Job? = null

    /** 本机通知转发实例，由入口启动与释放。 */
    @Volatile
    var localNotificationRelay: DesktopLocalNotificationRelay? = null
        private set

    /** 媒体控制端口实例，由入口启动与释放。 */
    @Volatile
    var mediaControl: DesktopMediaControlPort? = null
        private set

    /**
     * 登记设备管理器。
     *
     * 设备管理器在数据层之后创建，故由入口在创建后调用；
     * 端口侧每次查询时读取该提供者，避免持有过期实例。
     */
    fun registerDeviceManager(manager: DesktopDeviceManager) {
        knownDevices = { manager.knownDeviceUuids() }
        deviceMessagePort = { manager }
        onlineDevices = { manager.getAuthenticatedOnlineDevices() }
        deviceCallbackHost = { manager }
        deviceNameResolver = { uuid -> manager.resolveDevice(uuid)?.displayName }
    }

    /** 取设备回调宿主（供报文发送方使用）；未登记时返回 null。 */
    fun callbackHost(): DeviceCallbackHost? = deviceCallbackHost()

    /** 设备名来源：设备管理器的全量快照，由 [registerDeviceManager] 注入。 */
    @Volatile
    private var deviceNameResolver: (String) -> String? = { null }

    /** 按 UUID 取设备显示名；未登记或查不到时返回 null。 */
    fun deviceNameOf(uuid: String): String? = runCatching { deviceNameResolver(uuid) }.getOrNull()

    /** 当前已认证在线的设备；主动推送（如测试页发送）按此遍历。 */
    fun authenticatedDevices(): List<DeviceInfo> = onlineDevices()

    /** 按 UUID 取在线设备；不存在时返回 null。 */
    fun findOnlineDevice(uuid: String): DeviceInfo? = onlineDevices().find { it.uuid == uuid }

    /** 初始化公共端存储与仓储单例；重复调用无副作用。 */
    fun initialize() {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val dbPath = databasePath()
            val dataStorePath = java.io.File(System.getProperty("user.home"), ".notifyrelay/notify_relay.preferences_pb").absolutePath
            val legacyConfig = LegacyAppConfigReader.read(dbPath)
            kotlinx.coroutines.runBlocking(Dispatchers.IO) {
                AppPreferences.initialize(dataStorePath, legacyConfig)
            }
            val repository = DatabaseRepository(AppDatabaseJvmFactory.create(dbPath))
            DatabaseRepository.initialize(repository)

            // 平台能力端口与有数据源的端口：按声明顺序安装，通知历史与超级岛历史直接读 Room
            listOf(
                { FormFactorPortRegistry.install(DesktopFormFactorPort) },
                { InstalledPackagesPortRegistry.install(DesktopInstalledPackagesPort) },
                { NativeFilterPortRegistry.install(NativeFilterBridge) },
                { LocalForwardPortRegistry.install(LocalForwardBridge) },
                { IconCodecPortRegistry.install(DesktopIconCodecPort) },
                { NotificationHistoryPortRegistry.install(DesktopHistoryPort(repository.appDao, repository.notificationRecordDao)) },
                { SuperIslandHistoryPortRegistry.install(DesktopSuperIslandHistoryPort(repository.appDao, repository.superIslandHistoryRepository)) },
                // 与 Android 共用仓储的端口
                { RemoteFilterPortRegistry.install(RemoteFilterRepository()) },
                { LocalFilterPortRegistry.install(LocalFilterRepository) },
                { AppIconPortRegistry.install(DesktopAppIconPort { deviceMessagePort() }) },
                { LocalAppsPortRegistry.install(DesktopLocalAppsPort()) },
                { RemoteAppsPortRegistry.install(DesktopRemoteAppsPort { deviceMessagePort() }) },
            ).forEach { it() }
            // 控制报文发送：系统媒体中心使用
            val sendMediaControl = { device: DeviceInfo, plaintext: String ->
                val host = deviceCallbackHost()
                host != null &&
                    runCatching {
                        host.sendDataMessage(device, "DATA_MEDIA_CONTROL", plaintext)
                    }.isSuccess
            }
            MiPlayAudioPortRegistry.install(DesktopMiPlayAudioPort())
            AudioRelayPortRegistry.install(DesktopAudioRelayPort(sendControl = sendMediaControl))
            // 系统媒体中心由入口在 Swing 事件线程上接线（见 Main.kt）
            DesktopSystemMediaControl
                .setSendControl(sendMediaControl)
            // 媒体状态上报：走 Rust 合并引擎（与 Android 同一条 DATA_MEDIAPLAY 通道），
            // 差异计算、合并与 ACK 由 core 负责，平台只交全量。
            val sendMediaState = { device: DeviceInfo, content: String, isEnd: Boolean ->
                NativeCore
                    .isReady() &&
                    runCatching {
                        NativeCore
                            .pushMediaState(device.uuid, content, isEnd, false)
                    }.getOrDefault(false)
            }
            mediaControl =
                DesktopMediaControlPort(
                    onlineDevices = { onlineDevices() },
                    sendControl = sendMediaControl,
                    sendMediaState = sendMediaState,
                )
            MediaControlPortRegistry.install(mediaControl!!)
            // 系统媒体中心按设备取当前会话：中继播放时优先展示对端曲目信息
            DesktopSystemMediaControl.setSessionProvider { uuid ->
                mediaControl?.store?.sessionOf(uuid)
            }
            // 媒体会话 → 叠加层状态：由叠加层窗口直接渲染，不经位图与进程转换
            overlayMediaObserver =
                overlayScope.launch {
                    // 接收端状态变化时同步本机会话与上报
                    launch {
                        MiPlayAudioPortRegistry.current?.updates?.collect {
                            mediaControl?.refreshReceiverSession()
                        }
                    }
                    mediaControl!!.sessionsFlow().collect { sessions ->
                        // 映射中已不存在的设备：从叠加层移除
                        val stale =
                            DesktopOverlayStore.mediaSessions.keys
                                .filterNot { sessions.containsKey(it) }
                        stale.forEach(DesktopOverlayStore::removeMedia)
                        sessions.forEach { (deviceUuid, snapshot) ->
                            DesktopOverlayStore
                                .putMedia(deviceUuid, snapshot)
                        }
                        // 中继播放时同步源设备会话到系统媒体中心
                        DesktopSystemMediaControl
                            .onSessions(sessions)
                    }
                }
            SuperIslandConfigPortRegistry.install(DesktopSuperIslandConfigPort())

            // 剪贴板同步：收发判定在 Rust core，平台只做系统剪贴板读写
            clipboardSync =
                DesktopClipboardSyncPort(
                    { onlineDevices() },
                )

            // 文件通道：窗口拖放、文件选择器与共享目标都经它登记批次，事件同时镜像到传输列表
            fileShare = DesktopFileSharePort()
            FileTransferEventListenerRegistry
                .install(fileShare!!)

            // 置顶应用由公共仓库承担，端口直接暴露其状态流
            PinnedAppsPortRegistry.install(DesktopPinnedAppsPort)

            // 本机通知采集与转发：采集经 winbridge 的 WinRT 桥，转发委托公共网关
            localNotificationRelay = DesktopLocalNotificationRelay { deviceMessagePort() }

            loadLogLevel { key, default -> AppPreferences.get(prefInt(key), default) }
            DebugFlags.load { key, default -> AppPreferences.get(prefBoolean(key), default) }

            initialized = true
        }
    }
}
