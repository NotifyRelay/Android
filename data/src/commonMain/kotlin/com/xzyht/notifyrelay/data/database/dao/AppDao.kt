package com.xzyht.notifyrelay.data.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.xzyht.notifyrelay.data.database.entity.AppEntity

/**
 * 应用DAO接口
 * 定义应用信息的增删改查操作
 */
@Dao
interface AppDao {
    /**
     * 根据包名获取应用
     */
    @Query("SELECT * FROM apps WHERE packageName = :packageName")
    suspend fun getByPackageName(packageName: String): AppEntity?

    /**
     * 根据应用显示名获取应用。
     *
     * 用于把本机通知的应用名映射为远端已同步应用的包名（对齐 Windows `FindPackageByAppName`）。
     * 同名应用可能来自不同设备，取首个命中。
     */
    @Query("SELECT * FROM apps WHERE appName = :appName LIMIT 1")
    suspend fun getByAppName(appName: String): AppEntity?

    /**
     * 批量根据包名获取应用
     */
    @Query("SELECT * FROM apps WHERE packageName IN (:packageNames)")
    suspend fun getByPackageNames(packageNames: List<String>): List<AppEntity>

    /**
     * 插入或更新应用
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(app: AppEntity)

    /**
     * 批量插入或更新应用
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(apps: List<AppEntity>)

    /**
     * 删除应用
     */
    @Delete
    suspend fun delete(app: AppEntity)

    /**
     * 标记图标为缺失
     */
    @Query("UPDATE apps SET isIconMissing = 1, lastUpdated = :lastUpdated WHERE packageName = :packageName")
    suspend fun markIconAsMissing(
        packageName: String,
        lastUpdated: Long,
    )
}
