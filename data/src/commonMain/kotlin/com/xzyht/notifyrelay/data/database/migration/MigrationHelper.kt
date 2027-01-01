package com.xzyht.notifyrelay.data.database.migration

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.data.AppPreferences
import com.xzyht.notifyrelay.data.database.dao.AppDao
import com.xzyht.notifyrelay.data.database.dao.AppDeviceDao
import com.xzyht.notifyrelay.data.database.dao.NotificationRecordDao
import com.xzyht.notifyrelay.data.database.dao.SuperIslandHistoryDao
import com.xzyht.notifyrelay.data.database.entity.AppDeviceEntity
import com.xzyht.notifyrelay.data.database.entity.AppEntity
import com.xzyht.notifyrelay.data.database.entity.NotificationRecordEntity
import com.xzyht.notifyrelay.data.database.entity.SuperIslandHistoryEntity
import com.xzyht.notifyrelay.data.platform.LegacyStoragePortRegistry
import com.xzyht.notifyrelay.data.prefBoolean
import com.xzyht.notifyrelay.domain.feature.notification.history.SuperIslandHistoryContent
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * 旧存储 → Room 的迁移逻辑。
 *
 * 平台差异（旧文件位置、已安装应用枚举）经 [LegacyStoragePortRegistry] 注入，
 * 本对象只保留与平台无关的解析与落库流程。
 */
object MigrationHelper {
    private const val TAG = "MigrationHelper"

    /** 迁移通知记录。 */
    suspend fun migrateNotifications(notificationRecordDao: NotificationRecordDao) {
        val files = LegacyStoragePortRegistry.current?.listNotificationRecordFiles() ?: emptyList()
        val entities = mutableListOf<NotificationRecordEntity>()

        for (fileName in files) {
            try {
                val deviceId = fileName.removePrefix("notification_records_").removeSuffix(".json")
                val raw = LegacyStoragePortRegistry.current?.readFile(fileName) ?: continue
                val records = legacyJson.decodeFromString<List<LegacyNotificationRecord>>(raw)

                for (record in records) {
                    entities.add(
                        NotificationRecordEntity(
                            key = record.key ?: "",
                            deviceUuid = if (deviceId == "local") "本机" else deviceId,
                            packageName = record.packageName ?: "",
                            groupPackage = record.packageName ?: "",
                            appName = record.appName,
                            title = record.title,
                            text = record.text,
                            time = record.time ?: 0L,
                        ),
                    )
                }
            } catch (e: Exception) {
                Logger.e(TAG, "迁移文件 " + fileName + " 失败: " + e.message, e)
            }
        }

        if (entities.isNotEmpty()) {
            // 分批插入，避免单次语句过大
            entities.chunked(100).forEach { notificationRecordDao.insertAll(it) }
        }
    }

    /** 迁移超级岛历史记录。 */
    suspend fun migrateSuperIslandHistory(superIslandHistoryDao: SuperIslandHistoryDao) {
        try {
            val raw =
                LegacyStoragePortRegistry.current
                    ?.readNotificationRecords("super_island_history")
                    ?: return
            val oldHistory = legacyJson.decodeFromString<List<LegacySuperIslandHistory>>(raw)

            val entities =
                oldHistory.mapNotNull { entry ->
                    try {
                        SuperIslandHistoryEntity(
                            id = entry.id ?: System.currentTimeMillis(),
                            content =
                                SuperIslandHistoryContent(
                                    sourceDeviceUuid = entry.sourceDeviceUuid ?: "",
                                    originalPackage = entry.originalPackage ?: "",
                                    mappedPackage = entry.mappedPackage ?: "",
                                    appName = entry.appName,
                                    title = entry.title,
                                    text = entry.text,
                                    paramV2Raw = entry.paramV2Raw,
                                    rawPayload = entry.rawPayload,
                                ),
                        ).apply { picMap = parseLegacyPicMap(entry.picMap) }
                    } catch (_: Exception) {
                        null
                    }
                }

            if (entities.isNotEmpty()) {
                superIslandHistoryDao.insertAll(entities)
            }
        } catch (e: Exception) {
            Logger.e(TAG, "迁移超级岛历史记录失败: " + e.message, e)
        }
    }

    /** 迁移应用信息与图标。 */
    suspend fun migrateApps(
        appDao: AppDao,
        appDeviceDao: AppDeviceDao,
    ) {
        try {
            val installedApps = LegacyStoragePortRegistry.current?.installedApps() ?: return
            val appEntities = mutableListOf<AppEntity>()
            val appDeviceEntities = mutableListOf<AppDeviceEntity>()

            for (app in installedApps) {
                try {
                    val iconBytes = app.iconPngBytes
                    appEntities.add(
                        AppEntity(
                            packageName = app.packageName,
                            appName = app.appName,
                            isSystemApp = app.isSystemApp,
                            iconBytes = iconBytes,
                            isIconMissing = iconBytes == null,
                            lastUpdated = System.currentTimeMillis(),
                        ),
                    )
                    appDeviceEntities.add(
                        AppDeviceEntity(
                            packageName = app.packageName,
                            sourceDevice = "local",
                            lastUpdated = System.currentTimeMillis(),
                        ),
                    )
                } catch (e: Exception) {
                    Logger.w(TAG, "迁移应用信息失败: " + app.packageName, e)
                }
            }

            if (appEntities.isNotEmpty()) {
                appDao.insertAll(appEntities)
                Logger.d(TAG, "迁移应用信息完成，共" + appEntities.size + "条")
            }
            if (appDeviceEntities.isNotEmpty()) {
                appDeviceDao.insertAll(appDeviceEntities)
                Logger.d(TAG, "迁移应用设备关联完成，共" + appDeviceEntities.size + "条")
            }
        } catch (e: Exception) {
            Logger.e(TAG, "迁移应用信息和图标失败: " + e.message, e)
        }
    }

    /** 清理旧的存储文件并标记迁移完成。 */
    suspend fun cleanupLegacyStorage() {
        val port = LegacyStoragePortRegistry.current ?: return
        port.listNotificationRecordFiles().forEach { port.deleteFile(it) }
        AppPreferences.put(prefBoolean("migration_completed"), true)
    }

    /** 检查是否需要迁移。 */
    fun shouldMigrate(): Boolean = !AppPreferences.get(prefBoolean("migration_completed"), false)
}

// ---------- 旧存储 JSON 模型 ----------

private val legacyJson =
    Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

/** 旧版通知记录文件（JSON 数组）的元素。 */
@Serializable
private data class LegacyNotificationRecord(
    val key: String? = null,
    val packageName: String? = null,
    val appName: String? = null,
    val title: String? = null,
    val text: String? = null,
    val time: Long? = null,
)

/** 旧版超级岛历史记录（JSON 数组）的元素。 */
@Serializable
private data class LegacySuperIslandHistory(
    val id: Long? = null,
    val sourceDeviceUuid: String? = null,
    val originalPackage: String? = null,
    val mappedPackage: String? = null,
    val appName: String? = null,
    val title: String? = null,
    val text: String? = null,
    val paramV2Raw: String? = null,
    val rawPayload: String? = null,
    val picMap: String? = null,
)
