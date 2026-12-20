package com.xzyht.notifyrelay.feature.share

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.feature.clipboard.CLIPBOARD_TYPE_IMAGE
import com.xzyht.notifyrelay.feature.clipboard.CLIPBOARD_TYPE_TEXT
import com.xzyht.notifyrelay.feature.clipboard.ClipboardSender
import com.xzyht.notifyrelay.feature.device.service.DeviceConnectionManagerSingleton
import com.xzyht.notifyrelay.port.file.AndroidFileSharePort
import com.xzyht.notifyrelay.shared.platform.port.file.LocalFileSharePort
import com.xzyht.notifyrelay.shared.platform.port.file.ShareFile
import com.xzyht.notifyrelay.shared.platform.port.file.ShareKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 分享内容分流。
 *
 * 单条文本或单张图片且未超过剪贴板通道阈值时，直接按剪贴板报文发给全部在线设备；
 * 其余内容进入文件通道，由 [LocalFileSharePort] 提供目标选择。
 *
 * 内容读取（MIME、大小、图片解码、文本落盘）在 IO 线程完成：调用方是透明分享入口或
 * 选择器回调，都在主线程上，不能承担整份内容的读取。
 */
class ShareIntakeRouter(
    context: Context,
    private val fileSharePortProvider: () -> AndroidFileSharePort,
) {
    companion object {
        private const val TAG = "ShareIntake"
    }

    private val appContext = context.applicationContext

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * 处理一次外部分享。
     *
     * @param onDispatched 分流落地后的回调（主线程）；参数为是否需要用户选择目标设备
     */
    fun route(
        intake: ShareIntakeParser.ShareIntake,
        onDispatched: (needsTargetPicker: Boolean) -> Unit = {},
    ) {
        if (intake.isEmpty) {
            onDispatched(false)
            return
        }
        scope.launch {
            val decision =
                runCatching { classify(intake) }
                    .onFailure { Logger.e(TAG, "分享分流失败", it) }
                    .getOrNull() ?: Decision.None
            withContext(Dispatchers.Main) {
                dispatch(decision)
                onDispatched(decision is Decision.File)
            }
        }
    }

    /**
     * 按内容形态与大小判定去向。
     *
     * 只读一份内容的大小与形态，不发起任何网络动作。
     */
    private fun classify(intake: ShareIntakeParser.ShareIntake): Decision {
        val text = intake.text
        val uris = intake.uris
        if (uris.isEmpty()) {
            val payload = text ?: return Decision.None
            if (payload.isEmpty()) return Decision.None
            val bytes = payload.toByteArray(Charsets.UTF_8).size.toLong()
            if (ShareDecision.useClipboard(payload, 0, null, bytes)) return Decision.ClipboardText(payload)
            val file = writeTempText(payload) ?: return Decision.None
            return Decision.File(
                ShareKind.CLIPBOARD_TEXT,
                listOf(ShareFile(file.name, "text/plain", file.absolutePath, file.length())),
            )
        }
        if (uris.size == 1) {
            val uri = uris.first()
            val mime = mimeOf(uri)
            val size = contentLength(uri)
            if (mime.startsWith("image/") && ShareDecision.useClipboard(null, 1, mime, size)) {
                readImageBase64(uri)?.let { return Decision.ClipboardImage(it) }
            }
            return Decision.File(ShareKind.FILE, listOf(ShareFile(displayName(uri, mime), mime, uri.toString(), size)))
        }
        return Decision.File(
            ShareKind.FILE,
            uris.map { uri ->
                val mime = mimeOf(uri)
                ShareFile(displayName(uri, mime), mime, uri.toString(), contentLength(uri))
            },
        )
    }

    /** 把判定结果交给对应通道；在主线程执行。 */
    private fun dispatch(decision: Decision) {
        when (decision) {
            Decision.None -> Unit
            is Decision.ClipboardText -> {
                if (!hasOnlineDevice()) return
                ClipboardSender.send(
                    DeviceConnectionManagerSingleton.getDeviceAdmin(appContext),
                    CLIPBOARD_TYPE_TEXT,
                    decision.text,
                    appContext,
                    force = true,
                )
            }
            is Decision.ClipboardImage -> {
                if (!hasOnlineDevice()) return
                ClipboardSender.send(
                    DeviceConnectionManagerSingleton.getDeviceAdmin(appContext),
                    CLIPBOARD_TYPE_IMAGE,
                    decision.base64,
                    appContext,
                    force = true,
                )
            }
            is Decision.File -> fileSharePortProvider().requestShare(decision.kind, decision.files)
        }
    }

    private fun hasOnlineDevice(): Boolean =
        runCatching {
            DeviceConnectionManagerSingleton
                .getDeviceQuery(appContext)
                .getAuthenticatedOnlineDevices()
                .isNotEmpty()
        }.getOrDefault(false)

    private fun writeTempText(text: String): File? =
        try {
            val dir = DownloadDirResolver.cacheDir(appContext)
            File(dir, "clipboard_" + System.currentTimeMillis() + ".txt").also { it.writeText(text) }
        } catch (e: Exception) {
            Logger.e(TAG, "写入超长文本失败", e)
            null
        }

    private fun readImageBase64(uri: Uri): String? =
        try {
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                Base64.encodeToString(input.readBytes(), Base64.NO_WRAP)
            }
        } catch (e: Exception) {
            Logger.e(TAG, "读取图片失败", e)
            null
        }

    private fun mimeOf(uri: Uri): String = appContext.contentResolver.getType(uri) ?: "application/octet-stream"

    private fun contentLength(uri: Uri): Long =
        try {
            appContext.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
        } catch (_: Exception) {
            0L
        }

    private fun displayName(
        uri: Uri,
        mime: String,
    ): String {
        val fromProvider =
            runCatching {
                appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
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

    /** 一次分享的去向。 */
    private sealed interface Decision {
        /** 无可发送内容。 */
        data object None : Decision

        /** 按剪贴板文本报文发送。 */
        data class ClipboardText(
            val text: String,
        ) : Decision

        /** 按剪贴板图片报文发送。 */
        data class ClipboardImage(
            val base64: String,
        ) : Decision

        /** 进入文件通道，由用户选择目标设备。 */
        data class File(
            val kind: ShareKind,
            val files: List<ShareFile>,
        ) : Decision
    }
}
