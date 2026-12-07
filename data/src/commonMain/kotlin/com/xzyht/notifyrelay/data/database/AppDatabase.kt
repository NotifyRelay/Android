@file:Suppress("SpellCheckingInspection")

package com.xzyht.notifyrelay.data.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.xzyht.notifyrelay.data.database.dao.AppConfigDao
import com.xzyht.notifyrelay.data.database.dao.AppDao
import com.xzyht.notifyrelay.data.database.dao.AppDeviceDao
import com.xzyht.notifyrelay.data.database.dao.FileTransferHistoryDao
import com.xzyht.notifyrelay.data.database.dao.FilterListDao
import com.xzyht.notifyrelay.data.database.dao.NotificationRecordDao
import com.xzyht.notifyrelay.data.database.dao.SuperIslandHistoryDao
import com.xzyht.notifyrelay.data.database.dao.SuperIslandImageDao
import com.xzyht.notifyrelay.data.database.dao.SuperIslandMirrorFilterDao
import com.xzyht.notifyrelay.data.database.entity.AppConfigEntity
import com.xzyht.notifyrelay.data.database.entity.AppDeviceEntity
import com.xzyht.notifyrelay.data.database.entity.AppEntity
import com.xzyht.notifyrelay.data.database.entity.BlackListEntryEntity
import com.xzyht.notifyrelay.data.database.entity.FileTransferHistoryEntity
import com.xzyht.notifyrelay.data.database.entity.FilterEntryEntity
import com.xzyht.notifyrelay.data.database.entity.NotificationRecordEntity
import com.xzyht.notifyrelay.data.database.entity.PackageGroupEntity
import com.xzyht.notifyrelay.data.database.entity.PackageGroupItemEntity
import com.xzyht.notifyrelay.data.database.entity.SuperIslandHistoryEntity
import com.xzyht.notifyrelay.data.database.entity.SuperIslandHistoryImageEntity
import com.xzyht.notifyrelay.data.database.entity.SuperIslandImageBindingEntity
import com.xzyht.notifyrelay.data.database.entity.SuperIslandImageEntity
import com.xzyht.notifyrelay.data.database.entity.SuperIslandMirrorFilterEntity
import com.xzyht.notifyrelay.data.database.entity.WhiteListEntryEntity

/**
 * Room数据库核心类
 * 定义数据库的版本、实体类和DAO接口
 *
 * 版本历史：
 * v1: 初始版本
 * v2: 删除notification_records表外键约束
 * v3: super_island_history表新增featureId字段
 * v4: 新增apps表和app_devices表
 * v5: notification_records表新增复合索引
 * v6: 新增超级岛图片去重表与绑定表
 * v7: 新增super_island_mirror_filters表
 * v8: 名单类配置从app_config移出为独立表（black_list_entries、white_list_entries、filter_entries、package_groups、package_group_items），镜像过滤默认包名入库
 * v9: devices 表退役，数据转存到 device_migration 供应用层一次性交给 Rust
 * v10: super_island_history.picMap 的 JSON 列拆为 super_island_history_images 关联表
 * v11: 新增 file_transfer_history 表
 * v12: file_transfer_history 新增 doneBytes 字段
 * v13: file_transfer_history 主键改为自增，xid 降为普通列
 * v14: super_island_history 增加分组键索引（mappedPackage + id、originalPackage + id）
 * v15: 清理超级岛历史同内容重复行
 * v16: super_island_history 增加事件指纹列，按指纹重新归并存量
 * v17: 回收超级岛历史中已无引用的图片
 */

@Database(
    entities = [
        AppConfigEntity::class,
        AppEntity::class,
        AppDeviceEntity::class,
        NotificationRecordEntity::class,
        SuperIslandHistoryEntity::class,
        SuperIslandHistoryImageEntity::class,
        SuperIslandImageEntity::class,
        SuperIslandImageBindingEntity::class,
        SuperIslandMirrorFilterEntity::class,
        BlackListEntryEntity::class,
        WhiteListEntryEntity::class,
        FilterEntryEntity::class,
        PackageGroupEntity::class,
        PackageGroupItemEntity::class,
        FileTransferHistoryEntity::class,
    ],
    version = 17,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    // DAO接口
    abstract fun appConfigDao(): AppConfigDao

    abstract fun appDao(): AppDao

    abstract fun appDeviceDao(): AppDeviceDao

    abstract fun notificationRecordDao(): NotificationRecordDao

    abstract fun superIslandHistoryDao(): SuperIslandHistoryDao

    abstract fun superIslandImageDao(): SuperIslandImageDao

    abstract fun superIslandMirrorFilterDao(): SuperIslandMirrorFilterDao

    abstract fun filterListDao(): FilterListDao

    abstract fun fileTransferHistoryDao(): FileTransferHistoryDao
}
