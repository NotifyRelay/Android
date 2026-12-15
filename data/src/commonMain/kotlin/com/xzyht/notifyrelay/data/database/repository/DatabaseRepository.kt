package com.xzyht.notifyrelay.data.database.repository

import com.xzyht.notifyrelay.data.database.AppDatabase
import com.xzyht.notifyrelay.data.database.dao.AppConfigDao
import com.xzyht.notifyrelay.data.database.dao.AppDao
import com.xzyht.notifyrelay.data.database.dao.AppDeviceDao
import com.xzyht.notifyrelay.data.database.dao.FileTransferHistoryDao
import com.xzyht.notifyrelay.data.database.dao.FilterListDao
import com.xzyht.notifyrelay.data.database.dao.NotificationRecordDao
import com.xzyht.notifyrelay.data.database.dao.SuperIslandHistoryDao
import com.xzyht.notifyrelay.data.database.dao.SuperIslandImageDao
import com.xzyht.notifyrelay.data.database.dao.SuperIslandMirrorFilterDao

/**
 * 数据层装配入口：构造各 DAO 与领域编排仓储，并持有进程内单例。
 *
 * 不提供数据访问方法；单表读写由暴露的 DAO 直接承担，跨表编排由暴露的领域仓储承担。
 */
class DatabaseRepository(
    database: AppDatabase,
) {
    companion object {
        /** 进程内唯一实例：由平台侧在启动时注入。 */
        @Volatile
        private var instance: DatabaseRepository? = null

        /** 注入进程内唯一实例。 */
        fun initialize(repository: DatabaseRepository) {
            instance = repository
        }

        /** 是否已注入实例。 */
        fun isInitialized(): Boolean = instance != null

        /** 获取进程内唯一实例；未初始化时抛出异常。 */
        fun getInstance(): DatabaseRepository = instance ?: error("数据层未初始化：请先调用 Storage.initialize(repository)")
    }

    /** 应用配置键值表。 */
    val appConfigDao: AppConfigDao = database.appConfigDao()

    /** 应用表。 */
    val appDao: AppDao = database.appDao()

    /** 应用与设备关联表。 */
    val appDeviceDao: AppDeviceDao = database.appDeviceDao()

    /** 过滤名单与包名等价组。 */
    val filterListDao: FilterListDao = database.filterListDao()

    /** 文件传输历史。 */
    val fileTransferHistoryDao: FileTransferHistoryDao = database.fileTransferHistoryDao()

    /** 通知记录表。 */
    val notificationRecordDao: NotificationRecordDao = database.notificationRecordDao()

    /** 超级岛历史表。 */
    val superIslandHistoryDao: SuperIslandHistoryDao = database.superIslandHistoryDao()

    /** 超级岛图片表。 */
    val superIslandImageDao: SuperIslandImageDao = database.superIslandImageDao()

    /** 超级岛镜像过滤包名表。 */
    val superIslandMirrorFilterDao: SuperIslandMirrorFilterDao = database.superIslandMirrorFilterDao()

    /** 应用与设备关联的联合写入编排。 */
    val appRepository = AppRepository(appDao, appDeviceDao)

    /** 通知记录留存裁剪编排。 */
    val notificationRepository = NotificationRecordRepository(notificationRecordDao)

    /** 超级岛历史与图片的跨表编排。 */
    val superIslandHistoryRepository = SuperIslandHistoryRepository(superIslandHistoryDao, superIslandImageDao)

    /** 设备表退役迁移临时表。 */
    val deviceMigrationRepository = DeviceMigrationRepository(database)
}
