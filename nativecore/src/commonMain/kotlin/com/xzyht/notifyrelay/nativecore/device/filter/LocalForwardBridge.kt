package com.xzyht.notifyrelay.nativecore.device.filter

import com.xzyht.notifyrelay.nativecore.NativeCore
import notifyrelay.domain.feature.notification.filter.LocalForwardPort

/**
 * 本机转发判定端口：以 Rust core 为唯一实现。
 *
 * [shouldForward] 与 [normalizeTitle] 以核心实例为前提，未就绪时返回 null，由调用方按
 * fail-open 处理；[isSelfNotification] 是纯字符串判定，始终有结果。这里不做本地兜底，
 * 否则判定口径会重新分裂到平台侧。
 */
object LocalForwardBridge : LocalForwardPort {
    override fun shouldForward(
        filterSelf: Boolean,
        filterNoTitleOrText: Boolean,
        packageName: String,
        appName: String,
        title: String,
        text: String,
        entries: List<String>,
    ): Boolean? =
        NativeCore.shouldForwardLocalNotification(
            filterSelf,
            filterNoTitleOrText,
            packageName,
            appName,
            title,
            text,
            entries,
        )

    override fun normalizeTitle(title: String): String? = NativeCore.normalizeNotificationTitle(title)

    override fun isSelfNotification(
        packageName: String,
        appName: String,
    ): Boolean = NativeCore.isSelfNotification(packageName, appName)
}
