package com.xzyht.notifyrelay.data.database.migration

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.data.PersistenceManager
import com.xzyht.notifyrelay.data.Storage
import com.xzyht.notifyrelay.data.database.dao.AppDao
import com.xzyht.notifyrelay.data.database.dao.AppDeviceDao
import com.xzyht.notifyrelay.data.database.dao.NotificationRecordDao
import com.xzyht.notifyrelay.data.database.dao.SuperIslandHistoryDao
import com.xzyht.notifyrelay.data.database.entity.AppDeviceEntity
import com.xzyht.notifyrelay.data.database.entity.AppEntity
import com.xzyht.notifyrelay.data.database.entity.NotificationRecordEntity
import com.xzyht.notifyrelay.data.database.entity.SuperIslandHistoryEntity
import com.xzyht.notifyrelay.data.platform.LegacyStoragePortRegistry
import com.xzyht.notifyrelay.domain.feature.notification.history.SuperIslandHistoryContent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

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
        val files = PersistenceManager.getAllNotificationFiles()
        val entities = mutableListOf<NotificationRecordEntity>()

        for (fileName in files) {
            try {
                val deviceId = fileName.removePrefix("notification_records_").removeSuffix(".json")
                val raw = LegacyStoragePortRegistry.current?.readFile(fileName) ?: continue
                val records = Json.parseToJsonElement(raw).asArrayOfObjects()

                for (record in records) {
                    entities.add(
                        NotificationRecordEntity(
                            key = record.stringOr("key") ?: "",
                            deviceUuid = if (deviceId == "local") "本机" else deviceId,
                            packageName = record.stringOr("packageName") ?: "",
                            appName = record.stringOr("appName"),
                            title = record.stringOr("title"),
                            text = record.stringOr("text"),
                            time = record.longOr("time"),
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
            val oldHistory = Json.parseToJsonElement(raw).asArrayOfObjects()

            val entities =
                oldHistory.mapNotNull { entry ->
                    try {
                        SuperIslandHistoryEntity(
                            id = entry.longOr("id", System.currentTimeMillis()),
                            content =
                                SuperIslandHistoryContent(
                                    sourceDeviceUuid = entry.stringOr("sourceDeviceUuid") ?: "",
                                    originalPackage = entry.stringOr("originalPackage") ?: "",
                                    mappedPackage = entry.stringOr("mappedPackage") ?: "",
                                    appName = entry.stringOr("appName"),
                                    title = entry.stringOr("title"),
                                    text = entry.stringOr("text"),
                                    paramV2Raw = entry.stringOr("paramV2Raw"),
                                    rawPayload = entry.stringOr("rawPayload"),
                                ),
                        ).apply { picMap = parseLegacyPicMap(entry.stringOr("picMap")) }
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
    fun cleanupLegacyStorage() {
        val port = LegacyStoragePortRegistry.current ?: return
        PersistenceManager.getAllNotificationFiles().forEach { port.deleteFile(it) }
        Storage.putBoolean("migration_completed", true)
    }

    /** 检查是否需要迁移。 */
    fun shouldMigrate(): Boolean = !Storage.getBoolean("migration_completed", false)
}

// ---------- JSON 解析辅助 ----------

/** 把 JSON 元素当作对象数组；非数组时返回空列表。 */
private fun JsonElement.asArrayOfObjects(): List<JsonObject> =
    (this as? JsonArray)
        ?.mapNotNull { it as? JsonObject }
        ?: emptyList()

/** 读取字符串字段；缺失或非字符串返回 null。 */
private fun JsonObject.stringOr(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

/** 读取长整数字段；缺失时用 [default]。 */
private fun JsonObject.longOr(
    key: String,
    default: Long = 0L,
): Long {
    val p = this[key] as? JsonPrimitive ?: return default
    return p.longOrNull ?: p.intOrNull?.toLong() ?: p.content.toLongOrNull() ?: default
}
