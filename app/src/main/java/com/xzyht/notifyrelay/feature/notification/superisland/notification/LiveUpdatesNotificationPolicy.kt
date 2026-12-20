package com.xzyht.notifyrelay.feature.notification.superisland.notification

import android.app.NotificationManager
import android.os.Build
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.feature.notification.superisland.SuperIslandConfigUtils

/**
 * Live Updates 的版本门控与资格判定。
 *
 * 资格检查只记录不可用原因，不阻断发布；发布异常由调用方决定是否向上传播。
 */
internal object LiveUpdatesNotificationPolicy {
    internal const val TAG = "超级岛进度类型"

    /** 是否达到 Live Updates 所需系统版本。 */
    fun isSupportedSdk(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA

    /**
     * 发布前校验：系统版本、规范信息注入开关与提升通知资格。
     *
     * `validateSpecInjectionSwitches` 的异常继续向上传播；
     * 资格不可用或规范注入开关均未开启时只记录日志，返回 true 继续发布。
     */
    fun checkPublishEligibility(notificationManager: NotificationManager?): Boolean {
        if (!isSupportedSdk()) {
            Logger.w(TAG, "当前Android版本不支持Live Updates")
            return false
        }

        SuperIslandConfigUtils.validateSpecInjectionSwitches()

        if (!canUseLiveUpdates(notificationManager)) {
            Logger.w(TAG, "Live Updates不可用 - 请检查权限和设置，但仍尝试发送通知")
        }

        return true
    }

    /** 查询系统是否允许发布提升通知；manager 未初始化、版本不足或反射失败均返回 false。 */
    fun canUseLiveUpdates(notificationManager: NotificationManager?): Boolean {
        if (!isSupportedSdk()) {
            Logger.w(TAG, "canUseLiveUpdates: SDK版本 ${Build.VERSION.SDK_INT} < BAKLAVA")
            return false
        }

        if (notificationManager == null) {
            Logger.e(TAG, "canUseLiveUpdates: notificationManager未初始化")
            return false
        }

        try {
            val canPostPromotedNotificationsMethod = notificationManager.javaClass.getMethod("canPostPromotedNotifications")
            val result = canPostPromotedNotificationsMethod.invoke(notificationManager) as Boolean
            return result
        } catch (_: NoSuchMethodException) {
            Logger.w(TAG, "canUseLiveUpdates: 未找到canPostPromotedNotifications方法 - 设备可能不支持Live Updates")
            return false
        } catch (e: SecurityException) {
            Logger.w(TAG, "canUseLiveUpdates: 检查canPostPromotedNotifications时发生SecurityException: ${e.message}")
            return false
        } catch (e: IllegalAccessException) {
            Logger.w(TAG, "canUseLiveUpdates: 检查canPostPromotedNotifications时发生IllegalAccessException: ${e.message}")
            return false
        } catch (e: Exception) {
            Logger.w(TAG, "canUseLiveUpdates: 检查canPostPromotedNotifications时发生意外错误: ${e.message}")
            e.printStackTrace()
            return false
        }
    }
}
