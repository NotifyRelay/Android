package com.xzyht.notifyrelay.data.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 通知记录实体类
 * 对应原notification_records_*.json文件中的数据
 */
@Entity(
    tableName = "notification_records",
    indices = [
        Index(value = ["deviceUuid"]),
        Index(value = ["time"]),
        Index(value = ["packageName"]),
        Index(value = ["deviceUuid", "packageName", "time"]),
        Index(name = "index_notification_records_deviceUuid_groupPackage_time", value = ["deviceUuid", "groupPackage", "time"]),
    ],
)
data class NotificationRecordEntity(
    @PrimaryKey val key: String,
    val deviceUuid: String,
    val packageName: String,
    val appName: String?,
    val title: String?,
    val text: String?,
    val time: Long,
    val createdAt: Long = System.currentTimeMillis(),
    /** 通知历史分组键：映射后的本机等价包名；未映射时等于 packageName。 */
    val groupPackage: String = packageName,
)
