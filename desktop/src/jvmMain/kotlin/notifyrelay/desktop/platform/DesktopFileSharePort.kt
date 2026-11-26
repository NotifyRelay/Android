package notifyrelay.desktop.platform

import com.xzyht.notifyrelay.nativecore.device.transfer.FileTransferEventListener
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import notifyrelay.base.log.Logger
import notifyrelay.shared.ui.port.FileTransferEvents
import notifyrelay.shared.ui.port.ShareFile
import notifyrelay.shared.ui.port.ShareKind
import notifyrelay.shared.ui.port.SharedFileSharePort
import notifyrelay.shared.ui.port.TransferItem
import java.io.File

/**
 * 桌面端文件通道端口。
 *
 * 分享入口尚未接入：发起分享只给出提示，[pending] 恒为 null。
 * 传输列表镜像 core 事件，接收侧按 core 的落盘结果工作。
 * 端口同时是 core 的文件通道事件监听方。
 */
class DesktopFileSharePort :
    SharedFileSharePort(),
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
    }

    override fun requestShare(
        kind: ShareKind,
        files: List<ShareFile>,
    ) {
        Logger.w(TAG, "桌面端分享入口尚未接入，忽略 " + files.size + " 项内容")
        DesktopToastHost.show("桌面端分享入口尚未接入", DesktopToastHost.Duration.SHORT)
    }

    override fun confirm(targetUuid: String) = Unit

    override fun cancelTransfer(xid: UInt) {
        com.xzyht.notifyrelay.nativecore.NativeCore
            .fileCancel(xid)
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
        val json = runCatching { Json.parseToJsonElement(data) as? JsonObject }.getOrNull() ?: return
        val xid = json.longOf("xid")?.toUInt() ?: return
        if (xid == 0u) return
        val kind = FileTransferEvents.shareKindOf(json.stringOf("kind") ?: "")
        upsertTransfer(
            TransferItem(
                xid = xid,
                peerName = json.stringOf("peer")?.takeIf { it.isNotEmpty() } ?: deviceUuid,
                kind = kind,
                fileName =
                    json.stringOf("fileName")?.takeIf { it.isNotEmpty() }
                        ?: FileTransferEvents.labelOf(kind),
                done = json.longOf("done") ?: 0L,
                total = json.longOf("total") ?: 0L,
                state = FileTransferEvents.stateOf(event),
                errorCode = json.stringOf("errorCode")?.takeIf { it.isNotEmpty() },
                path = json.stringOf("path")?.takeIf { it.isNotEmpty() },
            ),
        )
    }
}

/** 取顶层字符串字段；缺失或非字符串返回 null。 */
private fun JsonObject.stringOf(field: String): String? = (this[field] as? JsonPrimitive)?.contentOrNull

/** 取顶层整数字段；缺失或非整数返回 null。 */
private fun JsonObject.longOf(field: String): Long? = (this[field] as? JsonPrimitive)?.longOrNull
