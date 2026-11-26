package com.xzyht.notifyrelay

import android.app.Application
import com.xzyht.notifyrelay.feature.appslist.AndroidAppIconCodecPort
import com.xzyht.notifyrelay.feature.appslist.AndroidAppIconPort
import com.xzyht.notifyrelay.feature.appslist.AndroidLocalAppsPort
import com.xzyht.notifyrelay.feature.appslist.AndroidPinnedAppsPort
import com.xzyht.notifyrelay.feature.appslist.AndroidRemoteAppsPort
import com.xzyht.notifyrelay.feature.media.AndroidAudioRelayPort
import com.xzyht.notifyrelay.feature.media.AndroidMediaControlPort
import com.xzyht.notifyrelay.feature.notification.history.AndroidNotificationHistoryPort
import com.xzyht.notifyrelay.feature.notification.history.AndroidSuperIslandHistoryPort
import com.xzyht.notifyrelay.feature.notification.superisland.config.AndroidSuperIslandConfigPort
import com.xzyht.notifyrelay.feature.platform.AndroidAppLabelPort
import com.xzyht.notifyrelay.feature.platform.AndroidFormFactorPort
import com.xzyht.notifyrelay.feature.platform.AndroidInstalledPackagesPort
import com.xzyht.notifyrelay.nativecore.device.appsync.IconCodecPortRegistry
import com.xzyht.notifyrelay.nativecore.device.filter.LocalForwardBridge
import com.xzyht.notifyrelay.nativecore.device.filter.NativeFilterBridge
import notifyrelay.base.log.installLoggerFileSink
import notifyrelay.data.DataLayerAndroid
import notifyrelay.data.Storage
import notifyrelay.data.filter.LocalFilterRepository
import notifyrelay.data.filter.RemoteFilterRepository
import notifyrelay.domain.feature.appslist.AppLabelPortRegistry
import notifyrelay.domain.feature.appslist.InstalledPackagesPortRegistry
import notifyrelay.domain.feature.appslist.RemoteAppsPortRegistry
import notifyrelay.domain.feature.media.AudioRelayPortRegistry
import notifyrelay.domain.feature.media.MediaControlPortRegistry
import notifyrelay.domain.feature.notification.filter.LocalFilterPortRegistry
import notifyrelay.domain.feature.notification.filter.LocalForwardPortRegistry
import notifyrelay.domain.feature.notification.filter.NativeFilterPortRegistry
import notifyrelay.domain.feature.notification.filter.RemoteFilterPortRegistry
import notifyrelay.domain.feature.notification.history.NotificationHistoryPortRegistry
import notifyrelay.domain.feature.notification.history.SuperIslandHistoryPortRegistry
import notifyrelay.domain.feature.notification.superisland.SuperIslandConfigPortRegistry
import notifyrelay.domain.platform.FormFactorPortRegistry
import notifyrelay.shared.feature.appslist.AppIconPortRegistry
import notifyrelay.shared.feature.appslist.LocalAppsPortRegistry
import notifyrelay.shared.feature.appslist.PinnedAppsPortRegistry
import notifyrelay.shared.ui.common.DebugFlags
import notifyrelay.shared.ui.screen.loadLogLevel

/**
 * 应用入口：初始化数据层，并把平台能力实现注册到公共端端口。
 */
class NotifyRelayApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        installLoggerFileSink(this)
        DataLayerAndroid.initialize(this)
        installPorts()
        loadPersistedFlags()
    }

    /** 注册公共端所需的能力端口。 */
    private fun installPorts() {
        FormFactorPortRegistry.install(AndroidFormFactorPort(this))
        InstalledPackagesPortRegistry.install(AndroidInstalledPackagesPort(this))
        AppLabelPortRegistry.install(AndroidAppLabelPort(this))
        NativeFilterPortRegistry.install(NativeFilterBridge)
        LocalForwardPortRegistry.install(LocalForwardBridge)
        IconCodecPortRegistry.install(AndroidAppIconCodecPort(this))

        AppIconPortRegistry.install(AndroidAppIconPort(this))
        LocalAppsPortRegistry.install(AndroidLocalAppsPort(this))
        PinnedAppsPortRegistry.install(AndroidPinnedAppsPort)
        RemoteAppsPortRegistry.install(AndroidRemoteAppsPort(this))
        LocalFilterPortRegistry.install(LocalFilterRepository)
        RemoteFilterPortRegistry.install(RemoteFilterRepository())
        MediaControlPortRegistry.install(AndroidMediaControlPort(this))
        AudioRelayPortRegistry.install(AndroidAudioRelayPort(this))
        SuperIslandConfigPortRegistry.install(AndroidSuperIslandConfigPort(this))
        NotificationHistoryPortRegistry.install(AndroidNotificationHistoryPort(this))
        SuperIslandHistoryPortRegistry.install(AndroidSuperIslandHistoryPort(this))

        // 文件通道：端口实例兼作 core 事件监听，落在进程级持有者上供剪贴板链路复用
        val fileSharePort =
            com.xzyht.notifyrelay.feature.share.AndroidFileSharePort(this) { kind, path ->
                com.xzyht.notifyrelay.feature.share.ShareClipboardWriter
                    .write(this, kind, path)
            }
        com.xzyht.notifyrelay.feature.share.FileSharePortHolder
            .install(fileSharePort)
        com.xzyht.notifyrelay.nativecore.device.transfer.FileTransferEventListenerRegistry
            .install(fileSharePort)
    }

    /** 装载日志级别与调试开关初值。 */
    private fun loadPersistedFlags() {
        loadLogLevel { key, default -> Storage.getInt(key, default) }
        DebugFlags.load { key, default -> Storage.getBoolean(key, default) }
    }
}
