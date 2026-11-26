package com.xzyht.notifyrelay.feature.share

import android.content.Context
import android.net.Uri
import com.xzyht.notifyrelay.nativecore.NativeCore
import com.xzyht.notifyrelay.nativecore.device.transfer.FileTransferEventListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import notifyrelay.base.log.Logger
import notifyrelay.shared.ui.port.FileTransferEvents
import notifyrelay.shared.ui.port.ShareFile
import notifyrelay.shared.ui.port.ShareKind
import notifyrelay.shared.ui.port.SharedFileSharePort
import notifyrelay.shared.ui.port.TransferItem
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 安卓端分享与文件通道端口。
 *
 * 组织待发送清单、调用 core 的文件通道、把 core 事件转成传输列表。
 * 落盘、分块、归档与上限判定全部在 core；本类只做平台侧内容准备与剪贴板回写。
 *
 * @param onFinished 传输完成回调：(kind, path)，用于按来源类型回写剪贴板
 */
class AndroidFileSharePort(
    context: Context,
    private val onFinished: (ShareKind, String?) -> Unit,
) : SharedFileSharePort(),
    FileTransferEventListener {
    private companion object {
        const val TAG = "FileShare"
    }

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun requestShare(
        kind: ShareKind,
        files: List<ShareFile>,
    ) = setPending(kind, files)

    override fun confirm(targetUuid: String) {
        val share = takePending() ?: return
        scope.launch {
            val payload =
                runCatching { buildFilesJson(share.files) }
                    .onFailure { Logger.e(TAG, "准备待发送文件失败", it) }
                    .getOrNull() ?: return@launch
            val result = NativeCore.fileSendOffer(targetUuid, coreKindOf(share.kind), payload)
            if (result.isNullOrBlank()) {
                Logger.w(TAG, "核心未就绪，文件通道发送跳过")
                return@launch
            }
            val json = runCatching { JSONObject(result) }.getOrNull() ?: return@launch
            if (!json.optBoolean("ok", false)) {
                Logger.w(TAG, "文件通道发起失败: " + json.optString("errorCode"))
            }
        }
    }

    override fun cancelTransfer(xid: UInt) {
        scope.launch { NativeCore.fileCancel(xid) }
    }

    override fun openDownloadDir() {
        DownloadDirOpener.open(appContext, DownloadDirResolver.resolve(appContext).path)
    }

    override fun onFileEvent(
        deviceUuid: String,
        event: String,
        data: String,
    ) {
        val json = runCatching { JSONObject(data) }.getOrNull() ?: return
        val xid = json.optInt("xid", 0).toUInt()
        if (xid == 0u) return
        val kind = FileTransferEvents.shareKindOf(json.optString("kind"))
        val item =
            TransferItem(
                xid = xid,
                peerName = json.optString("peer").ifEmpty { deviceUuid },
                kind = kind,
                fileName = json.optString("fileName").ifEmpty { FileTransferEvents.labelOf(kind) },
                done = json.optLong("done", 0L),
                total = json.optLong("total", 0L),
                state = FileTransferEvents.stateOf(event),
                errorCode = json.optString("errorCode").takeIf { it.isNotEmpty() },
                path = json.optString("path").takeIf { it.isNotEmpty() },
            )
        upsertTransfer(item)
        FileTransferService.publish(appContext, item)
        if (event == "completed") {
            onFinished(kind, item.path)
        }
    }

    /** 把平台引用整理成 core 需要的清单：content:// 先复制到缓存目录。 */
    private fun buildFilesJson(files: List<ShareFile>): String {
        val array = JSONArray()
        files.forEach { file ->
            val path =
                if (file.sourceRef.startsWith("content://")) {
                    copyToCache(Uri.parse(file.sourceRef), file.displayName)
                } else {
                    file.sourceRef
                } ?: return@forEach
            array.put(
                JSONObject().apply {
                    put("name", file.displayName)
                    put("path", path)
                    put("size", File(path).length())
                    put("mime", file.mimeType)
                },
            )
        }
        return array.toString()
    }

    private fun copyToCache(
        uri: Uri,
        displayName: String,
    ): String? {
        val target = File(DownloadDirResolver.cacheDir(appContext), displayName)
        return try {
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            target.absolutePath
        } catch (e: Exception) {
            Logger.e(TAG, "复制分享内容失败: " + displayName, e)
            null
        }
    }

    /** 分享来源类型到 core 的 kind 字段。 */
    private fun coreKindOf(kind: ShareKind): String = if (kind == ShareKind.FILE) "file" else "clipboard"
}
