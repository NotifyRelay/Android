package com.xzyht.notifyrelay.feature.notification.superisland

import android.content.Context
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.util.ToastUtils
import com.xzyht.notifyrelay.data.config.SuperIslandConfigPolicy
import com.xzyht.notifyrelay.domain.feature.notification.superisland.SpecInjectionMode
import com.xzyht.notifyrelay.domain.platform.FormFactorPortRegistry

/**
 * 超级岛配置工具（Android 侧门面）。
 *
 * 键定义、持久化编码与互斥推导的唯一实现位于公共端 [SuperIslandConfigPolicy]；
 * 本类只保留提示动作所需的 Android 形参，其余方法直接转发策略层。
 */
object SuperIslandConfigUtils {
    private const val TAG = "SuperIslandConfigUtils"

    /** 浮窗功能是否开启。 */
    fun isFloatingWindowEnabled(): Boolean = SuperIslandConfigPolicy.isFloatingWindowEnabled(FormFactorPortRegistry.current)

    /** 设置浮窗开关（与通知列表模式互斥）；返回展示通道是否发生变化。 */
    fun setFloatingWindowEnabled(enabled: Boolean): Boolean = SuperIslandConfigPolicy.setFloatingWindowEnabled(FormFactorPortRegistry.current, enabled)

    /** 通知列表模式是否开启。 */
    fun isNotificationListMode(): Boolean = SuperIslandConfigPolicy.isNotificationListMode(FormFactorPortRegistry.current)

    /** 设置通知列表模式（与浮窗互斥）；返回展示通道是否发生变化。 */
    fun setNotificationListMode(enabled: Boolean): Boolean = SuperIslandConfigPolicy.setNotificationListMode(FormFactorPortRegistry.current, enabled)

    /** 是否需要为通知设置点击/删除意图。 */
    fun needClickIntent(): Boolean = SuperIslandConfigPolicy.needClickIntent(FormFactorPortRegistry.current)

    /** 是否显示来自远端的超级岛。 */
    fun isRemoteSuperIslandDisplayEnabled(): Boolean = SuperIslandConfigPolicy.isRemoteDisplayEnabled()

    /** 设置是否显示来自远端的超级岛。 */
    fun setRemoteSuperIslandDisplayEnabled(enabled: Boolean) = SuperIslandConfigPolicy.setRemoteDisplayEnabled(enabled)

    /** 用户主动展示前的开关校验；被开关拦下时给出提示并返回 false。 */
    fun confirmManualRemoteSuperIslandDisplay(context: Context): Boolean {
        if (SuperIslandConfigPolicy.isRemoteDisplayEnabled()) return true
        ToastUtils.showShortToast(context, "超级岛显示开关已关闭")
        return false
    }

    /** 当前注入方式。 */
    fun getSpecInjectionMode(): SpecInjectionMode = SuperIslandConfigPolicy.specInjectionMode()

    /** 设置注入方式。 */
    fun setSpecInjectionMode(mode: SpecInjectionMode) = SuperIslandConfigPolicy.setSpecInjectionMode(mode)

    /** 规范信息注入是否开启（超级岛分支）。 */
    fun isSuperIslandSpecInjectionEnabled(): Boolean = getSpecInjectionMode() == SpecInjectionMode.SUPER_ISLAND

    /** 规范信息注入是否开启（Live Updates 分支）。 */
    fun isLiveUpdatesSpecInjectionEnabled(): Boolean = getSpecInjectionMode() == SpecInjectionMode.LIVE_UPDATES

    /** 是否至少有一种规范信息注入开启。 */
    fun isAnySpecInjectionEnabled(): Boolean = getSpecInjectionMode() != SpecInjectionMode.NONE

    /** 校验注入开关；两者都关闭时重置为 Live Updates。 */
    fun validateSpecInjectionSwitches() {
        if (!isAnySpecInjectionEnabled()) {
            setSpecInjectionMode(SpecInjectionMode.LIVE_UPDATES)
            Logger.w(TAG, "规范信息注入模式无效，已重置为 Live Updates")
        }
    }
}
