package com.xzyht.notifyrelay.desktop.platform.scrcpy

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.desktop.platform.window.DesktopPasswordPrompt
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpySettings
import java.util.concurrent.ConcurrentHashMap

/**
 * scrcpy 启动前的设备解锁与密码缓存。
 *
 * 设备锁屏时按配置的命令序列解锁。命令里的 %pwd% 替换为密码：
 * 超时大于 0 且缓存有效时复用缓存密码，否则弹窗询问并在超时大于 0 时缓存
 * （对齐 Windows ScrcpyPasswordCache）。
 */
internal object DesktopScrcpyUnlocker {
    private const val TAG = "DesktopScrcpy"

    /** 解锁命令中的密码占位符。 */
    private const val PASSWORD_PLACEHOLDER = "%pwd%"

    /** 密码缓存：设备 UUID → 密码条目。 */
    private val passwordCache = ConcurrentHashMap<String, PasswordEntry>()

    private data class PasswordEntry(
        val password: String,
        val cachedAt: Long,
        val timeoutMinutes: Int,
    )

    /**
     * 设备锁屏时按配置的命令序列解锁。
     *
     * 命令里的 %pwd% 替换为密码：超时大于 0 且缓存有效时复用缓存密码，
     * 否则弹窗询问并在超时大于 0 时缓存（对齐 Windows ScrcpyPasswordCache）。
     */
    fun unlockIfNeeded(
        adb: String,
        deviceUuid: String,
        serial: String,
        settings: ScrcpySettings,
    ) {
        if (adb.isBlank()) {
            Logger.w(TAG, "未配置 adb 路径，跳过解锁")
            return
        }
        if (!DesktopAdbRunner.isLocked(adb, serial)) return

        var commands = DesktopAdbRunner.parseCommands(settings.unlockCommands)
        if (commands.isEmpty()) {
            Logger.w(TAG, "已锁屏但未配置解锁命令")
            return
        }
        if (commands.any { it.contains(PASSWORD_PLACEHOLDER) }) {
            val password = resolvePassword(deviceUuid, settings.unlockTimeout) ?: return
            commands = commands.map { it.replace(PASSWORD_PLACEHOLDER, password) }
        }
        DesktopAdbRunner.unlock(adb, serial, commands)
    }

    /** 取解锁密码：优先命中缓存，否则弹窗询问。 */
    private fun resolvePassword(
        deviceUuid: String,
        timeoutMinutes: Int,
    ): String? {
        if (timeoutMinutes > 0) {
            val cached = passwordCache[deviceUuid]
            if (cached != null &&
                cached.timeoutMinutes == timeoutMinutes &&
                System.currentTimeMillis() <= cached.cachedAt + timeoutMinutes * 60_000L
            ) {
                return cached.password
            }
            passwordCache.remove(deviceUuid)
        }
        val password = DesktopPasswordPrompt.ask(deviceUuid) ?: return null
        if (timeoutMinutes > 0) {
            passwordCache[deviceUuid] = PasswordEntry(password, System.currentTimeMillis(), timeoutMinutes)
        }
        return password
    }
}
