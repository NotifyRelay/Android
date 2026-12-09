package com.xzyht.notifyrelay.desktop.overlay

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.desktop.platform.WinBridgeNative
import com.xzyht.notifyrelay.desktop.platform.window.DesktopToastHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 桌面端本地提示的发布点。
 *
 * 系统通知经 [WinBridgeNative] 发送到 Windows 通知中心；同一条内容写入
 * [DesktopOverlayStore] 由 Gamebar 小组件显示为通知卡片。系统通知未交给
 * 系统队列时回落到主窗口 Snackbar，保证提示不会静默丢失。
 *
 * 卡片写入需要在主线程完成：[DesktopOverlayStore] 持有 Compose 快照状态；
 * 系统通知可在后台线程投递，故三个通道拆成两段调度。
 */
internal object DesktopNotificationPresenter {
    private const val TAG = "DesktopNotification"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 本地提示的来源应用名，与聊天测试通知同一口径。 */
    private const val APP_NAME = "NotifyRelay"

    /** 本地提示的来源设备标签。 */
    private const val DEVICE_NAME = "本机"

    /**
     * 发布一条普通提示。
     *
     * @param title 通知标题，同时作为 Gamebar 卡片的标题
     * @param text 通知正文，同时作为 Gamebar 卡片的正文
     */
    fun publish(
        title: String,
        text: String,
    ) {
        publishWith(
            cardId = System.nanoTime(),
            title = title,
            text = text,
            progress = null,
            indeterminate = false,
            valueString = "",
        )
    }

    /**
     * 发布或更新一条文件传输通知。
     *
     * [xid] 相同的通知在系统通知中心与 Gamebar 卡片上都覆盖前一条，
     * 进度事件不会堆积成多条。
     *
     * @param progress 0.0..1.0 的进度；为空且 [indeterminate] 为 false 时不显示进度条
     * @param valueString 进度条右侧的补充文案，例如「已传 1.2 MB / 共 3.4 MB」
     * @param fallback 系统通知不可用时是否回落 Snackbar；逐包进度传 false，避免提示挤成队列
     */
    fun publishTransfer(
        xid: UInt,
        title: String,
        text: String,
        progress: Double?,
        indeterminate: Boolean,
        valueString: String,
        fallback: Boolean = true,
    ) {
        publishWith(
            cardId = xid.toLong(),
            title = title,
            text = text,
            progress = progress,
            indeterminate = indeterminate,
            valueString = valueString,
            fallback = fallback,
        )
    }

    /** 投递三个通道：系统通知、Gamebar 卡片、系统通知失败时的 Snackbar 兜底。 */
    private fun publishWith(
        cardId: Long,
        title: String,
        text: String,
        progress: Double?,
        indeterminate: Boolean,
        valueString: String,
        fallback: Boolean = true,
    ) {
        if (title.isBlank() && text.isBlank()) return
        scope.launch {
            val sent =
                if (progress != null || indeterminate) {
                    WinBridgeNative.showTransferNotification(
                        tag = cardId.toString(),
                        title = title,
                        text = text,
                        progress = progress,
                        indeterminate = indeterminate,
                        valueString = valueString,
                    )
                } else {
                    WinBridgeNative.showNotification(title, text)
                }
            withContext(Dispatchers.Main) {
                DesktopOverlayStore.addNotification(
                    NotificationEntry(
                        id = cardId,
                        appName = APP_NAME,
                        title = title,
                        text = text,
                        deviceName = DEVICE_NAME,
                    ),
                )
            }
            if (!sent && fallback) {
                Logger.w(TAG, "系统通知不可用，回落 Snackbar: " + title)
                val fallback = if (valueString.isBlank()) text else text + "（" + valueString + "）"
                DesktopToastHost.show(
                    if (fallback.isBlank()) title else title + "：" + fallback,
                    DesktopToastHost.Duration.LONG,
                )
            }
        }
    }
}
