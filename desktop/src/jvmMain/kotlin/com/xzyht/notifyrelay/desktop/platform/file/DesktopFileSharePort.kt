package com.xzyht.notifyrelay.desktop.platform.file

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.core.device.transfer.FileTransferClient
import com.xzyht.notifyrelay.core.device.transfer.FileTransferEventListener
import com.xzyht.notifyrelay.core.ffi.FileMeta
import com.xzyht.notifyrelay.desktop.DataLayerDesktop
import com.xzyht.notifyrelay.desktop.overlay.DesktopNotificationPresenter
import com.xzyht.notifyrelay.desktop.platform.window.DesktopToastHost
import com.xzyht.notifyrelay.shared.platform.port.file.FileTransferEvents
import com.xzyht.notifyrelay.shared.platform.port.file.ShareFile
import com.xzyht.notifyrelay.shared.platform.port.file.ShareKind
import com.xzyht.notifyrelay.shared.platform.port.file.SharedFileSharePort
import com.xzyht.notifyrelay.shared.platform.port.file.TransferItem
import com.xzyht.notifyrelay.shared.platform.port.file.TransferState
import com.xzyht.notifyrelay.shared.ui.common.format.bytesToReadable
import java.awt.Desktop
import java.io.File
import java.net.URI

/**
 * 桌面端文件通道端口。
 *
 * 窗口拖放与 MSIX 共享目标激活共用同一条待发送批次；
 * 待发送批次的登记、发起与取消由 [SharedFileSharePort] 统一实现。
 */
class DesktopFileSharePort :
    SharedFileSharePort(
        sendOffer = { targetUuid, kind, files ->
            val result = FileTransferClient.sendOffer(targetUuid, kind, files.map(::toCoreFileMeta))
            OfferResult(result.xid, result.errorCode, result.message)
        },
        cancelTransfer = { xid -> FileTransferClient.cancel(xid) },
        // 设备名取自设备管理器快照；查不到时保留 uuid，便于按日志定位
        deviceNameOf = { uuid -> DataLayerDesktop.deviceNameOf(uuid) },
    ),
    FileTransferEventListener {
    companion object {
        private const val TAG = "DesktopFileShare"

        /** 接收文件的落盘目录：用户下载目录下的 NotifyRelay。 */
        fun downloadDir(): File {
            val dir = File(System.getProperty("user.home"), "Downloads/NotifyRelay")
            if (!dir.exists()) dir.mkdirs()
            return dir
        }

        /** 文件通道临时目录（归档产物）。 */
        fun cacheDir(): File {
            val dir = File(System.getProperty("user.home"), ".notifyrelay/cache/file_transfer")
            if (!dir.exists()) dir.mkdirs()
            return dir
        }

        /** 按扩展名给出 MIME；未知时按二进制处理。 */
        fun mimeOf(name: String): String =
            when (name.substringAfterLast('.', "").lowercase()) {
                "png" -> "image/png"
                "jpg", "jpeg" -> "image/jpeg"
                "gif" -> "image/gif"
                "webp" -> "image/webp"
                "txt" -> "text/plain"
                "md" -> "text/markdown"
                "json" -> "application/json"
                "zip" -> "application/zip"
                "pdf" -> "application/pdf"
                "mp4" -> "video/mp4"
                "mp3" -> "audio/mpeg"
                else -> "application/octet-stream"
            }
    }

    /**
     * 接收一批外部路径（窗口拖放或共享目标）。
     *
     * 每项可为 `file:` URI 或绝对路径；目录展开一层，其余非文件项忽略。
     * 没有可用文件时不登记批次，并在主窗口提示。
     */
    fun sharePaths(paths: List<String>) {
        val candidates = paths.mapNotNull(::localFileOf)
        val sources =
            candidates
                .flatMap { file ->
                    if (file.isDirectory) file.listFiles()?.toList().orEmpty() else listOf(file)
                }.filter { it.isFile }
        if (sources.isEmpty()) {
            Logger.w(TAG, "没有可发送的文件：来源 " + paths.size + " 项，均非本地文件")
            DesktopToastHost.show("没有可发送的文件", DesktopToastHost.Duration.SHORT)
            return
        }
        if (sources.size < candidates.size) {
            Logger.w(TAG, "忽略 " + (candidates.size - sources.size) + " 个非文件条目")
        }
        Logger.i(TAG, "接收 " + sources.size + " 个待发送文件")
        requestShare(
            ShareKind.FILE,
            sources.map {
                ShareFile(
                    displayName = it.name,
                    mimeType = mimeOf(it.name),
                    sourceRef = it.absolutePath,
                    sizeBytes = it.length(),
                )
            },
        )
    }

    override fun openDownloadDir() {
        runCatching {
            Desktop
                .getDesktop()
                .open(downloadDir())
        }
    }

    override fun onFileEvent(
        deviceUuid: String,
        event: String,
        data: String,
    ) {
        // 缺 xid 的失败进不了传输列表：以通知提示一次，否则接收静默结束
        FileTransferEvents.unaddressedError(deviceUuid, event, data)?.let { failure ->
            Logger.w(TAG, "文件通道失败: " + failure.errorCode + " peer=" + failure.peer)
            DesktopNotificationPresenter.publish(
                title = "文件传输失败",
                text = "接收自 " + failure.peer + " 失败：" + FileTransferEvents.errorTextOf(failure.errorCode),
            )
            return
        }
        val parsed = FileTransferEvents.parse(deviceUuid, event, data) ?: return
        val item = upsertTransfer(parsed)
        // 与安卓 FileTransferService 同口径：每条事件更新同一条通知，进行中带进度条
        val (progress, indeterminate, valueString) = progressOf(item)
        DesktopNotificationPresenter.publishTransfer(
            xid = item.xid,
            title = item.fileName.ifEmpty { "文件传输" },
            text = FileTransferEvents.describe(item),
            progress = progress,
            indeterminate = indeterminate,
            valueString = valueString,
            fallback = shouldFallbackToSnackbar(item.state),
        )
    }
}

/**
 * 把一项外部来源折成本地文件。
 *
 * @param raw `file:` URI 或绝对路径
 * @return 本地文件或目录；空白项与非本机 URI 返回 null
 */
internal fun localFileOf(raw: String): File? {
    val text = raw.trim()
    if (text.isEmpty()) return null
    if (!text.startsWith("file:", ignoreCase = true)) return File(text)
    return runCatching { File(URI(text)) }.getOrNull()
}

/**
 * 系统通知不可用时是否回落主窗口 Snackbar。
 *
 * 逐包进度不回落：每次入队一条 3.5 秒的提示会把界面挤成队列；状态切换才提示。
 */
internal fun shouldFallbackToSnackbar(state: TransferState): Boolean = state != TransferState.RUNNING

/**
 * 进度三元组：(0..1 的进度、是否不确定、进度条右侧文案)。
 *
 * 等待确认时没有字节进度，用不确定进度；已完成的进度固定为 1；
 * 失败按已传字节与总量的比例显示。
 */
internal fun progressOf(item: TransferItem): Triple<Double?, Boolean, String> {
    if (item.state == TransferState.PENDING) return Triple(null, true, "等待确认")
    if (item.state == TransferState.COMPLETED) return Triple(1.0, false, bytesToReadable(item.total))
    if (item.total <= 0) return Triple(null, true, bytesToReadable(item.done))
    val value = (item.done.toDouble() / item.total.toDouble()).coerceIn(0.0, 1.0)
    return Triple(value, false, bytesToReadable(item.done) + " / " + bytesToReadable(item.total))
}

/** 分享项转为 core 的文件清单条目。 */
private fun toCoreFileMeta(file: ShareFile): FileMeta =
    FileMeta(
        name = file.displayName,
        path = file.sourceRef,
        size = file.sizeBytes.toULong(),
        mime = file.mimeType,
    )
