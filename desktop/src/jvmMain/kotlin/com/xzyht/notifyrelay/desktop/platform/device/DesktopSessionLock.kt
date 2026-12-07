package com.xzyht.notifyrelay.desktop.platform.device

import com.xzyht.notifyrelay.desktop.platform.WinBridgeNative

/**
 * 会话锁屏状态查询。
 *
 * 数据来自子模块 `desktop/winbridge`：判据是能否打开输入桌面 `Default`，
 * 锁屏后输入桌面被系统切换到 `Winlogon`，故对 `Default` 的 OpenInputDesktop 会失败。
 * 与 Windows `LocalNotificationListenerService.IsWorkstationLocked` 同思路。
 */
internal object DesktopSessionLock {
    /**
     * 会话是否已锁屏。
     *
     * @return true 已锁屏；原生库不可用或调用异常时返回 false（不把未知当锁屏）
     */
    fun isLocked(): Boolean = WinBridgeNative.isSessionLocked()
}
