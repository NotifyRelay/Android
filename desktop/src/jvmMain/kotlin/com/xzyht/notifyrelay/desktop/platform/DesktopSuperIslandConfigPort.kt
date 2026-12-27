package com.xzyht.notifyrelay.desktop.platform

import com.xzyht.notifyrelay.data.config.SuperIslandConfigPolicy
import com.xzyht.notifyrelay.domain.feature.notification.superisland.SpecInjectionMode
import com.xzyht.notifyrelay.domain.feature.notification.superisland.SuperIslandConfigPort
import com.xzyht.notifyrelay.domain.platform.FormFactorPortRegistry

/**
 * 超级岛配置：键与互斥推导委托公共策略。
 *
 * 桌面端非平板、无系统版本判定，故浮窗默认开、列表模式默认关；
 * 展示层未接线，[dismissAllRemote] 与 [switchChannel] 保持空操作。
 */
class DesktopSuperIslandConfigPort : SuperIslandConfigPort {
    private val formFactor get() = FormFactorPortRegistry.current

    override fun isRemoteDisplayEnabled(): Boolean = SuperIslandConfigPolicy.isRemoteDisplayEnabled()

    override fun setRemoteDisplayEnabled(enabled: Boolean) = SuperIslandConfigPolicy.setRemoteDisplayEnabled(enabled)

    override fun isFloatingWindowEnabled(): Boolean = SuperIslandConfigPolicy.isFloatingWindowEnabled(formFactor)

    override fun setFloatingWindowEnabled(enabled: Boolean): Boolean = SuperIslandConfigPolicy.setFloatingWindowEnabled(formFactor, enabled)

    override fun isNotificationListMode(): Boolean = SuperIslandConfigPolicy.isNotificationListMode(formFactor)

    override fun setNotificationListMode(enabled: Boolean): Boolean = SuperIslandConfigPolicy.setNotificationListMode(formFactor, enabled)

    override fun specInjectionMode(): SpecInjectionMode = SuperIslandConfigPolicy.specInjectionMode()

    override fun setSpecInjectionMode(mode: SpecInjectionMode) = SuperIslandConfigPolicy.setSpecInjectionMode(mode)

    override fun dismissAllRemote() = Unit

    override fun switchChannel() = Unit
}
