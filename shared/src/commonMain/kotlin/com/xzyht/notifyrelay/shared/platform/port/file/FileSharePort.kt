package com.xzyht.notifyrelay.shared.platform.port.file

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/** 分享内容的来源类型。 */
enum class ShareKind {
    /** 普通文件（任意类型）。 */
    FILE,

    /** 剪贴板文本（超出剪贴板通道阈值时经文件通道发送）。 */
    CLIPBOARD_TEXT,

    /** 剪贴板图片（超出剪贴板通道阈值时经文件通道发送）。 */
    CLIPBOARD_IMAGE,
}

/** 待发送的一项内容。
 *
 * @param sourceRef 平台侧引用：安卓为绝对路径或复制后的临时文件路径，桌面端为文件路径
 */
data class ShareFile(
    val displayName: String,
    val mimeType: String,
    val sourceRef: String,
    val sizeBytes: Long,
)

/** 等待用户选择目标设备的分享批次（目标设备单选）。 */
data class PendingShare(
    val kind: ShareKind,
    val files: List<ShareFile>,
)

/** 传输状态。 */
enum class TransferState {
    /** 已发出邀请，等待对端确认。 */
    PENDING,

    /** 正在传输。 */
    RUNNING,

    /** 已完成。 */
    COMPLETED,

    /** 失败或被取消。 */
    FAILED,
}

/** 传输方向。 */
enum class TransferDirection {
    /** 本机发出。 */
    OUTBOUND,

    /** 本机接收。 */
    INBOUND,
}

/** 传输列表的一项；字段与 core 的 on_file_event 数据契约一致。 */
data class TransferItem(
    val xid: UInt,
    val peerName: String,
    val kind: ShareKind,
    val fileName: String,
    val done: Long,
    val total: Long,
    val state: TransferState,
    val errorCode: String?,
    val path: String?,
    /** 方向；由 core 事件里的 direction 字段给出，缺失时为接收。 */
    val direction: TransferDirection = TransferDirection.INBOUND,
)

/** 分享与文件通道的界面端口；由宿主实现后注入。 */
interface FileSharePort {
    /** 等待选择目标设备的批次；null 表示没有待处理分享。 */
    val pending: StateFlow<PendingShare?>

    /** 进行中与最近完成的传输。 */
    val transfers: StateFlow<List<TransferItem>>

    /** 已发起发送的计数；宿主据此进入传输页。 */
    val sentCount: StateFlow<Int>

    /** 最近一次发起失败的原因；由宿主提示后经 [clearSendError] 置空。 */
    val sendError: StateFlow<String?>

    /** 入站传输事件流：对端发来新批次或某笔入站传输状态变化时发出。 */
    val inboundEvents: SharedFlow<TransferItem>

    /** 发起一次分享；需要选择目标设备时写入 [pending]。 */
    fun requestShare(
        kind: ShareKind,
        files: List<ShareFile>,
    )

    /** 取消待处理分享。 */
    fun cancelPending()

    /** 取走并发起最近一次失败原因（提示后调用）。 */
    fun clearSendError()

    /** 确认目标设备并开始传输。 */
    fun confirm(targetUuid: String)

    /** 取消一笔传输。 */
    fun cancelTransfer(xid: UInt)

    /** 打开接收落盘的下载目录。 */
    fun openDownloadDir()
}

/** 由宿主提供实现。 */
val LocalFileSharePort = staticCompositionLocalOf<FileSharePort?> { null }
