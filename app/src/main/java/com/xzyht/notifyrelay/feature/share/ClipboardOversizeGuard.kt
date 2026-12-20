package com.xzyht.notifyrelay.feature.share

import android.content.Context
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.shared.platform.port.file.ShareKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/**
 * 剪贴板超限内容的落地与登记。
 *
 * 后台没有界面可选目标设备，内容必须先在缓存目录落成文件再登记为待发送批次；
 * 只发提示而不登记批次会让「点击选择设备后以文件发送」这句话无法兑现。
 */
object ClipboardOversizeGuard {
    private const val TAG = "FileShare"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 一段文本的 UTF-8 字节数是否超过剪贴板通道阈值。 */
    fun isOversize(text: String): Boolean = text.toByteArray(Charsets.UTF_8).size > ShareDecision.CLIPBOARD_THRESHOLD

    /**
     * 把超限文本落盘、登记为待发送批次并发出一条提示。
     *
     * @param text 待发送文本
     */
    fun enqueueText(
        context: Context,
        text: String,
    ) {
        val appContext = context.applicationContext
        scope.launch {
            val file =
                runCatching {
                    val dir = DownloadDirResolver.cacheDir(appContext)
                    File(dir, "clipboard_" + System.currentTimeMillis() + ".txt").also { it.writeText(text) }
                }.onFailure { Logger.e(TAG, "超限文本落盘失败", it) }
                    .getOrNull() ?: return@launch
            ClipboardOversizeNotifier.notifyOversize(appContext, ShareKind.CLIPBOARD_TEXT, file)
        }
    }
}
