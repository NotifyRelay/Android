package com.xzyht.notifyrelay.feature.share

import android.content.Context
import android.net.Uri
import com.xzyht.notifyrelay.feature.clipboard.ClipboardSyncManager
import com.xzyht.notifyrelay.feature.device.service.DeviceConnectionManagerSingleton
import notifyrelay.base.log.Logger
import notifyrelay.shared.ui.port.LocalFileSharePort
import notifyrelay.shared.ui.port.ShareFile
import notifyrelay.shared.ui.port.ShareKind
import java.io.File

/**
 * 分享内容分流。
 *
 * 单条文本或单张图片且未超过剪贴板通道阈值时，直接按剪贴板报文发给全部在线设备；
 * 其余内容进入文件通道，由 [LocalFileSharePort] 提供目标选择。
 */
class ShareIntakeRouter(
    private val context: Context,
    private val fileSharePortProvider: () -> AndroidFileSharePort,
) {
    companion object {
        private const val TAG = "ShareIntake"

        /** 与 core 的 clipboard 阈值一致（2 MiB）。 */
        const val CLIPBOARD_THRESHOLD = ShareDecision.CLIPBOARD_THRESHOLD
    }

    /** 处理一次外部分享。 */
    fun route(intake: ShareIntakeParser.ShareIntake) {
        if (intake.isEmpty) return
        val deviceQuery = DeviceConnectionManagerSingleton.getDeviceQuery(context)
        val online = deviceQuery.getAuthenticatedOnlineDevices()

        val text = intake.text
        val uris = intake.uris
        if (uris.isEmpty() && !text.isNullOrEmpty()) {
            val bytes = text.toByteArray(Charsets.UTF_8).size.toLong()
            if (ShareDecision.useClipboard(text, 0, null, bytes)) {
                if (online.isEmpty()) return
                ClipboardSyncManager.sendClipboardData(
                    DeviceConnectionManagerSingleton.getDeviceAdmin(context),
                    ClipboardSyncManager.CLIPBOARD_TYPE_TEXT,
                    text,
                    context,
                    force = true,
                )
                return
            }
            val file = writeTempText(text) ?: return
            fileSharePortProvider().requestShare(
                ShareKind.CLIPBOARD_TEXT,
                listOf(ShareFile(file.name, "text/plain", file.absolutePath, file.length())),
            )
            return
        }

        if (uris.size == 1 && text.isNullOrEmpty()) {
            val uri = uris.first()
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
            if (mime.startsWith("image/")) {
                val size = contentLength(uri)
                if (ShareDecision.useClipboard(null, 1, mime, size)) {
                    val base64 = readImageBase64(uri)
                    if (base64 != null && online.isNotEmpty()) {
                        ClipboardSyncManager.sendClipboardData(
                            DeviceConnectionManagerSingleton.getDeviceAdmin(context),
                            ClipboardSyncManager.CLIPBOARD_TYPE_IMAGE,
                            base64,
                            context,
                            force = true,
                        )
                        return
                    }
                }
            }
            fileSharePortProvider().requestShare(
                ShareKind.FILE,
                listOf(ShareFile(displayName(uri, mime), mime, uri.toString(), contentLength(uri))),
            )
            return
        }

        val files =
            uris.map { uri ->
                val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                ShareFile(displayName(uri, mime), mime, uri.toString(), contentLength(uri))
            }
        fileSharePortProvider().requestShare(ShareKind.FILE, files)
    }

    private fun writeTempText(text: String): File? =
        try {
            val dir = DownloadDirResolver.cacheDir(context)
            File(dir, "clipboard_" + System.currentTimeMillis() + ".txt").also { it.writeText(text) }
        } catch (e: Exception) {
            Logger.e(TAG, "写入超长文本失败", e)
            null
        }

    private fun readImageBase64(uri: Uri): String? =
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                android.util.Base64.encodeToString(input.readBytes(), android.util.Base64.NO_WRAP)
            }
        } catch (e: Exception) {
            Logger.e(TAG, "读取图片失败", e)
            null
        }

    private fun contentLength(uri: Uri): Long =
        try {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
        } catch (e: Exception) {
            0L
        }

    private fun displayName(
        uri: Uri,
        mime: String,
    ): String {
        val fromProvider =
            runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
                }
            }.getOrNull()
        if (!fromProvider.isNullOrBlank()) return fromProvider
        return uri.lastPathSegment ?: ("share_" + System.currentTimeMillis() + extensionOf(mime))
    }

    private fun extensionOf(mime: String): String =
        when {
            mime.startsWith("image/png") -> ".png"
            mime.startsWith("image/jpeg") -> ".jpg"
            mime.startsWith("text/") -> ".txt"
            else -> ""
        }
}
