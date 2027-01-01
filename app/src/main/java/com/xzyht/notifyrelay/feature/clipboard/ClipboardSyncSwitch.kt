package com.xzyht.notifyrelay.feature.clipboard

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.data.AppPreferences
import com.xzyht.notifyrelay.data.prefBoolean

/**
 * 剪贴板同步的发送开关。
 *
 * 收发判定在 core，本开关只决定平台是否把本机内容交给 core 发送；
 * 与 Fcitx5 配对无关：关闭同步不撤销配对，重新开启不必重新配对。
 * 键与桌面端同值，两端表达同一件事。
 */
object ClipboardSyncSwitch {
    private const val TAG = "ClipboardSyncSwitch"

    /** 开关的偏好键。 */
    const val KEY_ENABLED = "clipboard_sync_enabled"

    /** 记忆化取值；偏好尚未初始化时按开启处理。 */
    @Volatile
    private var cached: Boolean? = null

    /** 当前是否允许发送本机剪贴板内容。 */
    fun isEnabled(): Boolean {
        cached?.let { return it }
        val value = runCatching { AppPreferences.get(prefBoolean(KEY_ENABLED), true) }.getOrDefault(true)
        cached = value
        return value
    }

    /** 写入开关；重复写入同一值无副作用。 */
    fun setEnabled(enabled: Boolean) {
        cached = enabled
        runCatching { AppPreferences.set(prefBoolean(KEY_ENABLED), enabled) }
            .onFailure { Logger.w(TAG, "写入剪贴板同步开关失败", it) }
    }
}
