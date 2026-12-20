package com.xzyht.notifyrelay.shared.platform.port.file

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.Flow

/**
 * 文件传输历史的一行。
 *
 * 字段与 core 的传输事件一一对应，方向与对端在写入时就已解析成展示值，
 * 读取方不需要再查设备表。
 */
data class FileTransferRecord(
    /** 记录 id；由历史表自增分配，删除与展示都以它为准。 */
    val id: Long,
    /** 对端展示名；解析失败时为 uuid。 */
    val peerName: String,
    val direction: TransferDirection,
    val kind: ShareKind,
    val fileName: String,
    /** 该笔传输的总字节数。 */
    val sizeBytes: Long,
    /** 已传字节数；0 表示旧记录未记录该值。 */
    val doneBytes: Long,
    val state: TransferState,
    val errorCode: String?,
    val path: String?,
    /** 记录起始时刻，用于排序与展示。 */
    val time: Long,
)

/**
 * 文件传输历史端口。
 *
 * 平台侧只承担持久化；界面经 [observe] 得到倒序列表，
 * 删除与清空由界面调用后自行依赖 [observe] 的新值刷新。
 */
interface FileTransferHistoryPort {
    /** 按起始时刻倒序观察全部历史。 */
    fun observe(): Flow<List<FileTransferRecord>>

    /** 删除单条历史。 */
    fun delete(id: Long)

    /** 清空全部历史。 */
    fun clear()
}

/** 由宿主提供实现。 */
val LocalFileTransferHistoryPort = staticCompositionLocalOf<FileTransferHistoryPort?> { null }
