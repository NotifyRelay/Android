package notifyrelay.data.database.history

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import notifyrelay.base.log.Logger
import notifyrelay.data.database.entity.FileTransferHistoryEntity
import notifyrelay.data.database.repository.DatabaseRepository

/**
 * 文件传输历史存储：终态写入、清空与观察列表。
 *
 * 只在传输到达终态（completed / failed）时写入一行；进行中的传输留在内存列表，
 * 不落库，因此库里每行都是已有结论的记录。写入与裁剪为异步投递（调用方不等待落库）。
 */
object FileTransferHistoryStore {
    private const val TAG = "FileTransferHistoryStore"

    /** 历史条数上限；与页面上限同源。 */
    const val MAX_ENTRIES = 600

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * 观察历史列表。
     *
     * 数据层未初始化（如进程启动早期）时返回空流，调用方无需区分两种「还没有记录」。
     */
    fun observe(): Flow<List<FileTransferHistoryEntity>> =
        if (DatabaseRepository.isInitialized()) {
            DatabaseRepository.getInstance().observeFileTransferHistory()
        } else {
            emptyFlow()
        }

    /**
     * 写入一条终态记录并裁剪到上限。
     *
     * @param record 已带终态的实体；同 id 记录被覆盖，重复事件不会产生多行。
     */
    fun append(record: FileTransferHistoryEntity) {
        scope.launch {
            try {
                val repository = DatabaseRepository.getInstance()
                repository.saveFileTransferHistory(record)
                repository.trimFileTransferHistory(MAX_ENTRIES)
            } catch (e: IllegalStateException) {
                Logger.w(TAG, "写入文件传输历史失败: id=" + record.id, e)
            }
        }
    }

    /** 删除单条记录。 */
    fun delete(id: Long) {
        scope.launch {
            try {
                DatabaseRepository.getInstance().deleteFileTransferHistory(id)
            } catch (e: IllegalStateException) {
                Logger.w(TAG, "删除文件传输历史失败: id=" + id, e)
            }
        }
    }

    /** 清空全部记录。 */
    fun clearAll() {
        scope.launch {
            try {
                DatabaseRepository.getInstance().clearFileTransferHistory()
            } catch (e: IllegalStateException) {
                Logger.w(TAG, "清空文件传输历史失败", e)
            }
        }
    }
}
