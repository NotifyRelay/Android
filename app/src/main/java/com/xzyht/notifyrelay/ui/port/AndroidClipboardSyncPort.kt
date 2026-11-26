package com.xzyht.notifyrelay.ui.port

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import notifyrelay.shared.ui.port.ClipboardSyncPort

/**
 * 安卓端剪贴板同步端口。
 *
 * 收发判定全在 core；安卓侧的限制是「后台读不到剪贴板」：
 * Android 10 起读剪贴板要求窗口处于焦点，因此「立即同步」经透明 Activity 完成读取与发送，
 * 与本类之外的通知栏手动同步共用同一条路径。
 */
internal class AndroidClipboardSyncPort(
    private val context: Context,
) : ClipboardSyncPort {
    /** 安卓的同步由剪贴板服务与 Fcitx5 广播驱动，恒为可同步状态。 */
    private val enabledState = MutableStateFlow(true)
    override val enabled: StateFlow<Boolean> = enabledState.asStateFlow()

    /** 监听来自系统剪贴板服务与 Fcitx5 广播，恒为可用。 */
    private val watchingState = MutableStateFlow(true)
    override val watching: StateFlow<Boolean> = watchingState.asStateFlow()

    private val resultState = MutableStateFlow<String?>(null)
    override val lastResult: StateFlow<String?> = resultState.asStateFlow()

    override fun setEnabled(enabled: Boolean) {
        enabledState.value = enabled
    }

    override fun syncNow() {
        val started =
            runCatching {
                val intent =
                    Intent(context, com.xzyht.notifyrelay.ui.activity.ClipboardSyncActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                    }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        resultState.value = if (started) "正在同步剪贴板" else "同步失败：无法打开同步界面"
    }
}
