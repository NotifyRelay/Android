package com.xzyht.notifyrelay.data.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 文件传输历史实体。
 *
 * 一行是一次传输：方向、对端与落盘路径都随行保存，
 * 状态只取终态（[state] 为 completed / failed）；进行中的传输只在内存列表里，不落库。
 *
 * 主键由本表自增分配，不复用 core 的 [xid]：core 每次启动都从 1 重新分配 xid，
 * 以它为键会让重启后的第一笔传输覆盖历史里的旧行。
 */
@Entity(
    tableName = "file_transfer_history",
    indices = [
        Index(name = "index_file_transfer_history_xid", value = ["xid"]),
        Index(name = "index_file_transfer_history_time", value = ["startedAt"]),
    ],
)
data class FileTransferHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** core 分配的传输 id，与同一笔传输的事件共用。 */
    val xid: Long,
    /** 对端展示名；由传输事件的对端 uuid 反查得到，查不到时回落 uuid。 */
    val peerName: String,
    /** 方向：out 为本机发出，in 为本机接收。 */
    val direction: String,
    /** 来源类型：file / clipboard_text / clipboard_image，与 core 元数据的 kind 同值。 */
    val kind: String,
    val fileName: String,
    /** 该笔传输的总字节数。 */
    val sizeBytes: Long,
    /** 已传字节数；失败时可能小于 [sizeBytes]，用于展示中断位置。 */
    val doneBytes: Long,
    /** 终态：completed / failed。 */
    val state: String,
    /** 失败原因码；成功时为 null。 */
    val errorCode: String?,
    /** 落盘路径；发出或失败时可能为 null。 */
    val path: String?,
    /** 记录起始时刻，用于排序。 */
    val startedAt: Long,
)
