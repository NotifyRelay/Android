package notifyrelay.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import notifyrelay.data.database.entity.FileTransferHistoryEntity

/**
 * 文件传输历史 DAO。
 */
@Dao
interface FileTransferHistoryDao {
    /** 按起始时刻倒序观察全部记录。 */
    @Query("SELECT * FROM file_transfer_history ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<FileTransferHistoryEntity>>

    /** 按起始时刻倒序取全部记录。 */
    @Query("SELECT * FROM file_transfer_history ORDER BY startedAt DESC")
    suspend fun getAll(): List<FileTransferHistoryEntity>

    /** 写入一条记录（同 id 覆盖）。 */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: FileTransferHistoryEntity)

    /** 按 id 删除单条记录。 */
    @Query("DELETE FROM file_transfer_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** 清空全部记录。 */
    @Query("DELETE FROM file_transfer_history")
    suspend fun clearAll()

    /** 只保留最新 [keepCount] 条记录。 */
    @Query("DELETE FROM file_transfer_history WHERE id NOT IN (SELECT id FROM file_transfer_history ORDER BY startedAt DESC LIMIT :keepCount)")
    suspend fun deleteOldest(keepCount: Int)

    /** 记录总数。 */
    @Query("SELECT COUNT(*) FROM file_transfer_history")
    suspend fun count(): Int
}
