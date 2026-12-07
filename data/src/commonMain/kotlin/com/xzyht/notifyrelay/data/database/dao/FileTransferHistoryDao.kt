package com.xzyht.notifyrelay.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.xzyht.notifyrelay.data.database.entity.FileTransferHistoryEntity
import kotlinx.coroutines.flow.Flow

/**
 * 文件传输历史 DAO。
 *
 * 历史条数上限由 [insertAndTrim] 在同一次事务里维持：写入与裁剪分开执行时，
 * 进程在两者之间被杀会留下超出上限的行。
 */
@Dao
abstract class FileTransferHistoryDao {
    /** 按起始时刻倒序观察全部记录。 */
    @Query("SELECT * FROM file_transfer_history ORDER BY startedAt DESC")
    abstract fun observeAll(): Flow<List<FileTransferHistoryEntity>>

    /** 按起始时刻倒序取全部记录。 */
    @Query("SELECT * FROM file_transfer_history ORDER BY startedAt DESC")
    abstract suspend fun getAll(): List<FileTransferHistoryEntity>

    /** 写入一条记录，返回本表分配的主键。 */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insert(record: FileTransferHistoryEntity): Long

    /** 按 id 删除单条记录。 */
    @Query("DELETE FROM file_transfer_history WHERE id = :id")
    abstract suspend fun deleteById(id: Long)

    /** 清空全部记录。 */
    @Query("DELETE FROM file_transfer_history")
    abstract suspend fun clearAll()

    /** 只保留最新 [keepCount] 条记录。 */
    @Query("DELETE FROM file_transfer_history WHERE id NOT IN (SELECT id FROM file_transfer_history ORDER BY startedAt DESC LIMIT :keepCount)")
    abstract suspend fun deleteOldest(keepCount: Int)

    /** 记录总数。 */
    @Query("SELECT COUNT(*) FROM file_transfer_history")
    abstract suspend fun count(): Int

    /**
     * 写入一条记录并把表裁到 [keepCount] 条。
     *
     * @param record 已带终态的实体
     * @param keepCount 保留的最大条数
     */
    @Transaction
    open suspend fun insertAndTrim(
        record: FileTransferHistoryEntity,
        keepCount: Int,
    ) {
        insert(record)
        deleteOldest(keepCount)
    }
}
