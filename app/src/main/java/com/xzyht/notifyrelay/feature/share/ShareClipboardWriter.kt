package com.xzyht.notifyrelay.feature.share

import android.content.ClipData
import android.content.Context
import androidx.core.content.FileProvider
import notifyrelay.base.log.Logger
import notifyrelay.shared.ui.port.ShareKind
import java.io.File

/**
 * 文件通道完成后的剪贴板回写。
 *
 * 只对剪贴板来源生效：文本写为纯文本，图片写成内容 URI（内容 URI 不会触发 Fcitx5 的文本广播）。
 * 普通文件只提示落盘路径，不改动剪贴板。
 */
object ShareClipboardWriter {
    private const val TAG = "FileShare"
    private const val CLIPBOARD_DIR = "clipboard"
    private const val AUTHORITY_SUFFIX = ".clipboard"

    /** 剪贴板文本回写的上限；超出只提示不写入。 */
    private const val MAX_TEXT_BYTES = 8L * 1024 * 1024

    /** 按来源类型回写剪贴板。 */
    fun write(
        context: Context,
        kind: ShareKind,
        path: String?,
    ) {
        if (kind == ShareKind.FILE || path.isNullOrEmpty()) return
        val file = File(path)
        if (!file.isFile) return
        val appContext = context.applicationContext
        val manager =
            appContext.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        when (kind) {
            ShareKind.CLIPBOARD_TEXT -> {
                if (file.length() > MAX_TEXT_BYTES) {
                    Logger.w(TAG, "剪贴板文本超过 8MB，仅落盘不写回: " + file.length())
                    return
                }
                val text =
                    try {
                        file.readText()
                    } catch (e: Exception) {
                        Logger.e(TAG, "读取回落文本失败", e)
                        return
                    }
                manager.setPrimaryClip(ClipData.newPlainText("synced_text", text))
            }
            ShareKind.CLIPBOARD_IMAGE -> {
                val dir = File(appContext.cacheDir, CLIPBOARD_DIR)
                if (!dir.exists() && !dir.mkdirs()) return
                val target = File(dir, file.name)
                try {
                    file.inputStream().use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    }
                } catch (e: Exception) {
                    Logger.e(TAG, "复制回落图片失败", e)
                    return
                }
                val uri =
                    FileProvider.getUriForFile(
                        appContext,
                        appContext.packageName + AUTHORITY_SUFFIX,
                        target,
                    )
                manager.setPrimaryClip(
                    ClipData.newUri(appContext.contentResolver, "synced_image", uri),
                )
            }
            ShareKind.FILE -> Unit
        }
    }
}
