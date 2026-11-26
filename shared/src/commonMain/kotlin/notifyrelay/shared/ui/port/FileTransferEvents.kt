package notifyrelay.shared.ui.port

/**
 * core 文件通道事件的解析入口。
 *
 * 平台侧只负责取 JSON 字段，事件名到 [TransferState] 与 [ShareKind] 的映射、
 * 缺省展示文本与传输项构造全部在此，两端共用同一份口径。
 */
object FileTransferEvents {
    /** 事件名是否为“已结束”。 */
    fun isTerminal(event: String): Boolean = event == "completed" || event == "failed" || event == "canceled"

    /** 事件名映射到传输状态；未识别的事件按 [TransferState.FAILED] 处理。 */
    fun stateOf(event: String): TransferState =
        when (event) {
            "offer_received", "accepted" -> TransferState.PENDING
            "progress" -> TransferState.RUNNING
            "completed" -> TransferState.COMPLETED
            else -> TransferState.FAILED
        }

    /** 事件里的 kind 字段映射到分享来源类型。 */
    fun shareKindOf(raw: String): ShareKind =
        when (raw) {
            "clipboard_text" -> ShareKind.CLIPBOARD_TEXT
            "clipboard_image" -> ShareKind.CLIPBOARD_IMAGE
            else -> ShareKind.FILE
        }

    /** 来源类型的展示名。 */
    fun labelOf(kind: ShareKind): String =
        when (kind) {
            ShareKind.CLIPBOARD_TEXT -> "剪贴板文本"
            ShareKind.CLIPBOARD_IMAGE -> "剪贴板图片"
            ShareKind.FILE -> "文件"
        }

    /** 失败原因码的展示文本。 */
    fun errorTextOf(code: String): String =
        when (code) {
            "no_download_dir" -> "对端未提供下载目录"
            "too_large" -> "文件超过设备内存上限"
            "write_failed" -> "写入文件失败"
            "peer_offline" -> "设备已离线"
            "timeout" -> "传输超时"
            "canceled" -> "已取消"
            "bad_chunk" -> "分块数据异常"
            "archive_failed" -> "归档失败"
            else -> "未知原因（" + code + "）"
        }
}
