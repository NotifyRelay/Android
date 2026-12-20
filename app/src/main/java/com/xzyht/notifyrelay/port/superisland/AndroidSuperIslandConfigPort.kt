package com.xzyht.notifyrelay.port.superisland

import android.content.Context
import com.xzyht.notifyrelay.domain.feature.notification.superisland.SpecInjectionMode
import com.xzyht.notifyrelay.domain.feature.notification.superisland.SuperIslandConfigPort
import com.xzyht.notifyrelay.feature.notification.superisland.SuperIslandConfigUtils
import com.xzyht.notifyrelay.feature.notification.superisland.replica.FloatingReplicaManager

/**
 * 超级岛配置端口（Android）。
 *
 * 配置读写委托公共策略；本类只补平台专属的展示副作用（撤下/切换通道）。
 */
class AndroidSuperIslandConfigPort(
    private val context: Context,
) : SuperIslandConfigPort {
    override fun isRemoteDisplayEnabled(): Boolean = SuperIslandConfigUtils.isRemoteSuperIslandDisplayEnabled()

    override fun setRemoteDisplayEnabled(enabled: Boolean) = SuperIslandConfigUtils.setRemoteSuperIslandDisplayEnabled(enabled)

    override fun isFloatingWindowEnabled(): Boolean = SuperIslandConfigUtils.isFloatingWindowEnabled()

    override fun setFloatingWindowEnabled(enabled: Boolean): Boolean = SuperIslandConfigUtils.setFloatingWindowEnabled(enabled)

    override fun isNotificationListMode(): Boolean = SuperIslandConfigUtils.isNotificationListMode()

    override fun setNotificationListMode(enabled: Boolean): Boolean = SuperIslandConfigUtils.setNotificationListMode(enabled)

    override fun specInjectionMode(): SpecInjectionMode = SuperIslandConfigUtils.getSpecInjectionMode()

    override fun setSpecInjectionMode(mode: SpecInjectionMode) = SuperIslandConfigUtils.setSpecInjectionMode(mode)

    override fun dismissAllRemote() = FloatingReplicaManager.dismissAllRemoteSuperIsland(context)

    override fun switchChannel() = FloatingReplicaManager.switchSuperIslandChannel(context)
}
