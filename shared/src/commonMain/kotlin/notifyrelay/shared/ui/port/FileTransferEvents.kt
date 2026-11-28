package notifyrelay.shared.ui.port

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * 文件通道事件的字段读取与清单序列化。
 *
 * 两端只负责把 core 的事件 JSON 与平台文件信息交进来，解析与编码只有一份实现。
 * 这里的 kind 取值与 core 的 `file_transfer` 元数据同源：`file`、`clipboard_text`、`clipboard_image`，
 * 收发两侧与落库的历史行共用同一套取值，任何一侧改动都会让「完成后回写剪贴板」失效。
 */
object FileTransferEvents {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * 解析一条 core 事件；缺 `xid` 或不是 JSON 时返回 null。
     *
     * 缺 `xid` 的失败（如接收端没有落盘目录）不入传输列表，另由 [unaddressedError] 读取。
     */
    fun parse(
        deviceUuid: String,
        event: String,
        data: String,
    ): TransferItem? {
        val obj = objectOf(data) ?: return null
        val xid = (obj["xid"] as? JsonPrimitive)?.longOrNull?.toUInt() ?: return null
        if (xid == 0u) return null
        val kind = shareKindOf((obj["kind"] as? JsonPrimitive)?.contentOrNull ?: "")
        return itemOf(
            xid = xid,
            peer = (obj["peer"] as? JsonPrimitive)?.contentOrNull.norEmpty(deviceUuid),
            kind = kind,
            fileName = (obj["fileName"] as? JsonPrimitive)?.contentOrNull ?: "",
            done = (obj["done"] as? JsonPrimitive)?.longOrNull ?: 0L,
            total = (obj["total"] as? JsonPrimitive)?.longOrNull ?: 0L,
            event = event,
            errorCode = (obj["errorCode"] as? JsonPrimitive)?.contentOrNull,
            path = (obj["path"] as? JsonPrimitive)?.contentOrNull,
            direction =
                if ((obj["direction"] as? JsonPrimitive)?.contentOrNull == "out") {
                    TransferDirection.OUTBOUND
                } else {
                    TransferDirection.INBOUND
                },
        )
    }

    /**
     * 一次无法归到具体传输的失败。
     *
     * core 在还没分配 xid 之前就终止的失败（例如接收端没有落盘目录）只带 `kind`、`peer` 与
     * `errorCode`，这类事件进不了传输列表，由宿主提示一次后结束。
     */
    data class UnaddressedFailure(
        val peer: String,
        val kind: ShareKind,
        val errorCode: String,
    )

    /** 读取缺 xid 的失败事件；不是失败事件或字段不全时返回 null。 */
    fun unaddressedError(
        deviceUuid: String,
        event: String,
        data: String,
    ): UnaddressedFailure? {
        if (!isTerminal(event)) return null
        val obj = objectOf(data) ?: return null
        val errorCode = (obj["errorCode"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotEmpty() } ?: return null
        return UnaddressedFailure(
            peer = (obj["peer"] as? JsonPrimitive)?.contentOrNull.norEmpty(deviceUuid),
            kind = shareKindOf((obj["kind"] as? JsonPrimitive)?.contentOrNull ?: ""),
            errorCode = errorCode,
        )
    }

    /**
     * 由平台文件信息生成 core 需要的清单。
     *
     * 路径与大小取平台提供的值：本模块不访问文件系统，存在性与大小由平台在准备阶段确定。
     */
    fun filesJson(files: List<ShareFile>): String =
        buildJsonArray {
            files.forEach { file ->
                add(
                    buildJsonObject {
                        put("name", file.displayName)
                        put("path", file.sourceRef)
                        put("size", file.sizeBytes)
                        put("mime", file.mimeType)
                    },
                )
            }
        }.toString()

    /** 分享来源类型到 core 的 kind 字段。 */
    fun coreKindOf(kind: ShareKind): String =
        when (kind) {
            ShareKind.FILE -> "file"
            ShareKind.CLIPBOARD_TEXT -> "clipboard_text"
            ShareKind.CLIPBOARD_IMAGE -> "clipboard_image"
        }

    /** 事件名是否为「已结束」。 */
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

    /** 由字段构造传输项，缺省展示文本在此统一。 */
    fun itemOf(
        xid: UInt,
        peer: String,
        kind: ShareKind,
        fileName: String,
        done: Long,
        total: Long,
        event: String,
        errorCode: String?,
        path: String?,
        direction: TransferDirection = TransferDirection.INBOUND,
    ): TransferItem =
        TransferItem(
            xid = xid,
            peerName = peer,
            kind = kind,
            fileName = fileName.ifEmpty { labelOf(kind) },
            done = done,
            total = total,
            state = stateOf(event),
            errorCode = errorCode?.takeIf { it.isNotEmpty() },
            path = path?.takeIf { it.isNotEmpty() },
            direction = direction,
        )

    /** 事件 JSON 的对象形态；不是 JSON 对象时返回 null。 */
    private fun objectOf(data: String): JsonObject? = runCatching { json.parseToJsonElement(data) as? JsonObject }.getOrNull()
}

private fun String?.norEmpty(fallback: String): String = if (this.isNullOrEmpty()) fallback else this
