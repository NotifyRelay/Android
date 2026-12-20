package com.xzyht.notifyrelay.feature.share

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.util.ToastUtils
import java.io.File

/**
 * 打开文件通道的落盘目录。
 *
 * 用系统的 DocumentsUI 直接定位到目标目录：目录经 `content://com.android.externalstorage.documents`
 * 表达，签名即「打开这个文件夹」，不需要把目录作为文件内容授权给别的应用，
 * 也不受 `file://` 的 StrictMode 限制。
 *
 * 无 DocumentsUI 或目录在应用私有区时回退为打开应用的文件传输页。
 */
object DownloadDirOpener {
    private const val TAG = "FileShare"

    /** 外部存储的 DocumentsProvider authority。 */
    private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"

    /** 目录的 MIME 类型。 */
    private const val MIME_DIRECTORY = "vnd.android.document/directory"

    /**
     * 打开 [path]。
     *
     * 目录不存在时先创建；全部候选方式都不可用时只提示，不抛异常——
     * 本方法由界面点击和通知点击触发，崩溃会带走整个应用。
     *
     * @param onFallback 无可用方式打开目录时的替代动作（进入应用的文件传输页）
     */
    fun open(
        context: Context,
        path: String,
        onFallback: (() -> Unit)? = null,
    ) {
        if (path.isEmpty()) return
        val dir = File(path)
        if (!dir.exists() && !dir.mkdirs()) {
            Logger.w(TAG, "下载目录不存在且无法创建: " + path)
        }
        val opened = openByDocuments(context, dir) || runCatching { onFallback?.invoke() }.isSuccess
        if (!opened) {
            Logger.w(TAG, "没有可打开目录的应用: " + path)
            ToastUtils.showShortToast(context, "没有可打开文件目录的应用")
        }
    }

    /**
     * 目录的打开方式；不在外部存储上时返回 null。
     *
     * 供通知的 PendingIntent 复用：通知点击与界面点击必须落到同一个目标。
     * document id 整串作为一段路径追加，`:` 与 `/` 由 Uri.Builder 百分号编码；
     * DocumentsUI 按编码后的 `primary%3ADownload%2F…` 解析该 id。
     */
    fun intentFor(path: String): Intent? {
        val relative = externalRelativePath(File(path)) ?: return null
        val documentId = "primary:" + relative
        val uri =
            Uri
                .Builder()
                .scheme("content")
                .authority(EXTERNAL_STORAGE_AUTHORITY)
                .appendPath("document")
                .appendPath(documentId)
                .build()
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, MIME_DIRECTORY)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    /** 用 DocumentsUI 打开外部存储上的目录；不在外部存储上时返回 false。 */
    private fun openByDocuments(
        context: Context,
        dir: File,
    ): Boolean {
        val intent = intentFor(dir.absolutePath) ?: return false
        return runCatching { context.startActivity(intent) }
            .onFailure { Logger.w(TAG, "DocumentsUI 打开目录失败: " + dir.absolutePath, it) }
            .isSuccess
    }

    /**
     * 目录在外部存储上的相对路径（形如 `Download/NotifyRelay`）。
     *
     * 路径不在 `/storage/emulated/0` 或 `/sdcard` 之下时返回 null。
     */
    private fun externalRelativePath(dir: File): String? =
        externalRoots().firstNotNullOfOrNull { root ->
            val absolute = dir.absolutePath
            if (absolute == root) "" else absolute.removePrefix(root + File.separator).takeIf { it != absolute }
        }

    /** 外部存储根的候选绝对路径。`/sdcard` 是旧设备的兼容别名，与主根并存不重复。 */
    private fun externalRoots(): List<String> =
        buildList {
            runCatching {
                Environment
                    .getExternalStorageDirectory()
                    ?.absolutePath
            }.getOrNull()
                ?.let(::add)
            add("/sdcard")
        }
}
