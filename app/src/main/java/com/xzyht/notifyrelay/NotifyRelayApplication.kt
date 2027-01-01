package com.xzyht.notifyrelay

import android.app.Application
import com.xzyht.notifyrelay.base.log.installLoggerFileSink
import com.xzyht.notifyrelay.core.device.appsync.IconCodecPortRegistry
import com.xzyht.notifyrelay.core.device.filter.LocalForwardBridge
import com.xzyht.notifyrelay.core.device.filter.NativeFilterBridge
import com.xzyht.notifyrelay.core.device.transfer.FileTransferEventListenerRegistry
import com.xzyht.notifyrelay.data.AppPreferences
import com.xzyht.notifyrelay.data.DataLayerAndroid
import com.xzyht.notifyrelay.data.filter.LocalFilterRepository
import com.xzyht.notifyrelay.data.filter.RemoteFilterRepository
import com.xzyht.notifyrelay.data.prefBoolean
import com.xzyht.notifyrelay.data.prefInt
import com.xzyht.notifyrelay.domain.feature.appslist.AppLabelPortRegistry
import com.xzyht.notifyrelay.domain.feature.appslist.InstalledPackagesPortRegistry
import com.xzyht.notifyrelay.domain.feature.appslist.RemoteAppsPortRegistry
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
import com.xzyht.notifyrelay.feature.share.FileSharePortHolder
import com.xzyht.notifyrelay.feature.share.ShareClipboardWriter
import com.xzyht.notifyrelay.port.AndroidAppLabelPort
import com.xzyht.notifyrelay.port.AndroidFormFactorPort
import com.xzyht.notifyrelay.port.AndroidInstalledPackagesPort
import com.xzyht.notifyrelay.port.appslist.AndroidAppIconCodecPort
import com.xzyht.notifyrelay.port.appslist.AndroidAppIconPort
import com.xzyht.notifyrelay.port.appslist.AndroidLocalAppsPort
import com.xzyht.notifyrelay.port.appslist.AndroidPinnedAppsPort
import com.xzyht.notifyrelay.port.appslist.AndroidRemoteAppsPort
import com.xzyht.notifyrelay.port.file.AndroidFileSharePort
import com.xzyht.notifyrelay.port.media.AndroidAudioRelayPort
import com.xzyht.notifyrelay.port.media.AndroidMediaControlPort
import com.xzyht.notifyrelay.port.media.AndroidMiPlayAudioPort
import com.xzyht.notifyrelay.port.notification.AndroidNotificationHistoryPort
import com.xzyht.notifyrelay.port.superisland.AndroidSuperIslandConfigPort
import com.xzyht.notifyrelay.port.superisland.AndroidSuperIslandHistoryPort
import com.xzyht.notifyrelay.shared.feature.appslist.AppIconPortRegistry
import com.xzyht.notifyrelay.shared.feature.appslist.LocalAppsPortRegistry
import com.xzyht.notifyrelay.shared.feature.appslist.PinnedAppsPortRegistry
import com.xzyht.notifyrelay.shared.ui.common.runtime.DebugFlags
import com.xzyht.notifyrelay.shared.ui.pages.about.loadLogLevel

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
        listOf(
            { FormFactorPortRegistry.install(AndroidFormFactorPort(this)) },
            { InstalledPackagesPortRegistry.install(AndroidInstalledPackagesPort(this)) },
            { AppLabelPortRegistry.install(AndroidAppLabelPort(this)) },
            { NativeFilterPortRegistry.install(NativeFilterBridge) },
            { LocalForwardPortRegistry.install(LocalForwardBridge) },
            { IconCodecPortRegistry.install(AndroidAppIconCodecPort(this)) },
            { AppIconPortRegistry.install(AndroidAppIconPort(this)) },
            { LocalAppsPortRegistry.install(AndroidLocalAppsPort(this)) },
            { PinnedAppsPortRegistry.install(AndroidPinnedAppsPort) },
            { RemoteAppsPortRegistry.install(AndroidRemoteAppsPort(this)) },
            { LocalFilterPortRegistry.install(LocalFilterRepository) },
            { RemoteFilterPortRegistry.install(RemoteFilterRepository()) },
            { MediaControlPortRegistry.install(AndroidMediaControlPort(this)) },
            { MiPlayAudioPortRegistry.install(AndroidMiPlayAudioPort(this)) },
            { AudioRelayPortRegistry.install(AndroidAudioRelayPort(this)) },
            { SuperIslandConfigPortRegistry.install(AndroidSuperIslandConfigPort(this)) },
            { NotificationHistoryPortRegistry.install(AndroidNotificationHistoryPort(this)) },
            { SuperIslandHistoryPortRegistry.install(AndroidSuperIslandHistoryPort(this)) },
            // 文件通道：端口实例兼作 core 事件监听，落在进程级持有者上供剪贴板链路复用
            {
                val fileSharePort =
                    AndroidFileSharePort(this) { kind, path ->
                        ShareClipboardWriter.write(this, kind, path)
                    }
                FileSharePortHolder.install(fileSharePort)
                FileTransferEventListenerRegistry.install(fileSharePort)
            },
        ).forEach { it() }
    }

    /** 装载日志级别与调试开关初值。 */
    private fun loadPersistedFlags() {
        loadLogLevel { key, default -> AppPreferences.get(prefInt(key), default) }
        DebugFlags.load { key, default -> AppPreferences.get(prefBoolean(key), default) }
    }
}
