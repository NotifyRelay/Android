package com.xzyht.notifyrelay.shared.platform.port.file

import com.xzyht.notifyrelay.data.database.entity.FileTransferHistoryEntity
import com.xzyht.notifyrelay.data.database.history.FileTransferHistoryStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * [FileTransferHistoryPort] 的持久化实现。
 *
 * 读写都落在 Room 的 `file_transfer_history` 表：界面观察表、删除与清空直接操作表，
 * 两端共用同一份实现，平台侧只决定何时把表接进组合。
 */
object StoredFileTransferHistoryPort : FileTransferHistoryPort {
    override fun observe(): Flow<List<FileTransferRecord>> = FileTransferHistoryStore.observe().map { rows -> rows.map(::toRecord) }

    override fun delete(id: Long) = FileTransferHistoryStore.delete(id)

    override fun clear() = FileTransferHistoryStore.clearAll()

    /** 行 → 展示模型；无法识别的枚举值按最近的语义回落，不让旧行拖垮整页。 */
    private fun toRecord(row: FileTransferHistoryEntity): FileTransferRecord =
        FileTransferRecord(
            id = row.id,
            peerName = row.peerName,
            direction = if (row.direction == DIRECTION_OUT) TransferDirection.OUTBOUND else TransferDirection.INBOUND,
            kind = FileTransferEvents.shareKindOf(row.kind),
            fileName = row.fileName,
            sizeBytes = row.sizeBytes,
            doneBytes = row.doneBytes,
            state = if (row.state == STATE_COMPLETED) TransferState.COMPLETED else TransferState.FAILED,
            errorCode = row.errorCode,
            path = row.path,
            time = row.startedAt,
        )

    /**
     * 把一条终态传输写成历史行。
     *
     * 主键由表自增，[item] 的 xid 只作追溯用的普通列：core 每次启动都从 1 重新分配 xid，
     * 以它为键会让重启后的传输覆盖旧行。
     */
    fun record(item: TransferItem) {
        FileTransferHistoryStore.append(
            FileTransferHistoryEntity(
                xid = item.xid.toLong(),
                peerName = item.peerName,
                direction = if (item.direction == TransferDirection.OUTBOUND) DIRECTION_OUT else DIRECTION_IN,
                kind = FileTransferEvents.coreKindOf(item.kind),
                fileName = item.fileName,
                sizeBytes = if (item.total > 0) item.total else item.done,
                doneBytes = item.done,
                state = if (item.state == TransferState.COMPLETED) STATE_COMPLETED else STATE_FAILED,
                errorCode = item.errorCode,
                path = item.path,
                startedAt = System.currentTimeMillis(),
            ),
        )
    }

    private const val DIRECTION_OUT = "out"
    private const val DIRECTION_IN = "in"
    private const val STATE_COMPLETED = "completed"
    private const val STATE_FAILED = "failed"
}
