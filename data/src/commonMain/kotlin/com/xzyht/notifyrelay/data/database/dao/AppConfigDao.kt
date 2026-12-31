package com.xzyht.notifyrelay.data.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.xzyht.notifyrelay.data.database.entity.AppConfigEntity

/**
 * 应用配置DAO接口
 * 定义应用配置的增删改查操作
 */
@Dao
interface AppConfigDao {
    /**
     * 根据key获取配置值
     */
    @Query("SELECT value FROM app_config WHERE `key` = :key")
    suspend fun getValue(key: String): String?

    /** 读取全部旧配置，供首次迁移到 DataStore 使用。 */
    @Query("SELECT * FROM app_config")
    suspend fun getAll(): List<AppConfigEntity>

    /**
     * 插入或更新配置
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(config: AppConfigEntity)

    /**
     * 批量插入或更新配置
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(configs: List<AppConfigEntity>)

    /**
     * 删除配置
     */
    @Delete
    suspend fun delete(config: AppConfigEntity)
}
