package com.xzyht.notifyrelay.port.clipboard

import android.content.Context
import android.content.Intent
import com.xzyht.notifyrelay.feature.clipboard.ClipboardSyncSwitch
import com.xzyht.notifyrelay.shared.platform.port.clipboard.ClipboardSyncPortBase
import com.xzyht.notifyrelay.ui.activity.ClipboardSyncActivity

/**
 * 安卓端剪贴板同步端口。
 *
 * 收发判定全在 core；安卓侧的限制是「后台读不到剪贴板」：
 * Android 10 起读剪贴板要求窗口处于焦点，因此「立即同步」经透明 Activity 完成读取与发送，
 * 与本类之外的通知栏手动同步共用同一条路径。
 *
 * 同步开关只决定是否发送本机剪贴板内容，与 Fcitx5 配对无关：
 * 关闭后配对保留，重新开启不必再配对。
 */
internal class AndroidClipboardSyncPort(
    private val context: Context,
) : ClipboardSyncPortBase(
        initialEnabled = runCatching { ClipboardSyncSwitch.isEnabled() }.getOrDefault(true),
        initialWatching = true,
    ) {
    override fun persistEnabled(enabled: Boolean) {
        ClipboardSyncSwitch.setEnabled(enabled)
    }

    override fun syncNow() {
        if (!enabled.value) {
            setLastResult("同步已关闭")
            return
        }
        val started =
            runCatching {
                val intent =
                    Intent(context, ClipboardSyncActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                    }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        setLastResult(if (started) "正在同步剪贴板" else "同步失败：无法打开同步界面")
    }
}
