package notifyrelay.desktop.platform

import com.xzyht.notifyrelay.nativecore.device.transfer.FileTransferClient
import com.xzyht.notifyrelay.nativecore.device.transfer.FileTransferEventListener
import notifyrelay.base.log.Logger
import notifyrelay.shared.ui.port.FileTransferEvents
import notifyrelay.shared.ui.port.ShareFile
import notifyrelay.shared.ui.port.ShareKind
import notifyrelay.shared.ui.port.SharedFileSharePort
import java.io.File

/**
 * 桌面端文件通道端口。
 *
 * 窗口拖放与 MSIX 共享目标激活共用同一条待发送批次；
 * 待发送批次的登记、发起与取消由 [SharedFileSharePort] 统一实现。
 */
class DesktopFileSharePort :
    SharedFileSharePort(
        sendOffer = { targetUuid, kind, filesJson ->
            FileTransferClient.sendOffer(targetUuid, kind, filesJson)
        },
        cancelTransfer = { xid -> FileTransferClient.cancel(xid) },
        // 设备名取自设备管理器快照；查不到时保留 uuid，便于按日志定位
        deviceNameOf = { uuid -> notifyrelay.desktop.DataLayerDesktop.deviceNameOf(uuid) },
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
     * 目录展开一层；不存在的路径与目录内的非文件项忽略。
     */
    fun sharePaths(paths: List<String>) {
        val sources =
            paths
                .map(::File)
                .flatMap { file ->
                    if (file.isDirectory) file.listFiles()?.toList().orEmpty() else listOf(file)
                }.filter { it.isFile }
        if (sources.isEmpty()) {
            Logger.w(TAG, "没有可发送的文件")
            return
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
            java.awt.Desktop
                .getDesktop()
                .open(downloadDir())
        }
    }

    override fun onFileEvent(
        deviceUuid: String,
        event: String,
        data: String,
    ) {
        FileTransferEvents.parse(deviceUuid, event, data)?.let(::upsertTransfer)
    }
}
