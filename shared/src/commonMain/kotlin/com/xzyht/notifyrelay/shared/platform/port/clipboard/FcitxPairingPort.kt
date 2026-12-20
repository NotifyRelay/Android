package com.xzyht.notifyrelay.shared.platform.port.clipboard

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Fcitx5 剪贴板配对的平台契约。
 *
 * 只有安卓存在 Fcitx5 输入法；桌面端不提供该端口，剪贴板页据此隐藏整段配对 UI。
 * 配对状态由实现方持有并持久化，界面只读结果。
 */
interface FcitxPairingPort {
    /** 是否已完成配对。 */
    fun isPaired(): Boolean

    /** 从持久化状态恢复配对标记；进入页面时调用一次。 */
    fun restore()

    /** 绑定配对服务；未配对且切到 Fcitx5 模式时调用。 */
    fun bind()

    /** 撤销配对。 */
    fun revoke()

    /**
     * 用配对码发起配对。
     *
     * @param code 6 位配对码
     * @param onResult 配对结果回调；线程由实现决定
     */
    fun requestPairing(
        code: String,
        onResult: (Boolean) -> Unit,
    )
}

/** 由宿主提供实现；未提供时视为该平台没有 Fcitx5。 */
val LocalFcitxPairingPort = staticCompositionLocalOf<FcitxPairingPort?> { null }
