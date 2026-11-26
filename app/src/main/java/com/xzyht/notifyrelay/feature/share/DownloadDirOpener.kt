package com.xzyht.notifyrelay.feature.share

import android.content.Context
import android.content.Intent
import android.net.Uri
import notifyrelay.base.log.Logger
import notifyrelay.base.util.IntentUtils
import java.io.File

/**
 * 打开文件通道的落盘目录。
 *
 * 优先交给系统的文件管理器；无可用应用时回退为打开父目录。
 */
object DownloadDirOpener {
    private const val TAG = "FileShare"

    /** 以系统文件管理器打开 [path]。 */
    fun open(
        context: Context,
        path: String,
    ) {
        if (path.isEmpty()) return
        val dir = File(path)
        if (!dir.exists() && !dir.mkdirs()) {
            Logger.w(TAG, "下载目录不存在且无法创建: " + path)
            return
        }
        val intent =
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse("file://" + dir.absolutePath), "resource/folder")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        if (!runCatching { context.startActivity(intent) }.isSuccess) {
            IntentUtils.startActivity(context, Intent.ACTION_VIEW, Uri.parse("file://" + dir.absolutePath), true)
        }
    }
}
