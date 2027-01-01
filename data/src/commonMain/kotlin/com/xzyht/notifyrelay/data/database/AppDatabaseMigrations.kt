@file:Suppress("SpellCheckingInspection")

package com.xzyht.notifyrelay.data.database

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import com.xzyht.notifyrelay.base.config.FilterConfigDefaults
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.data.database.history.SuperIslandContentFingerprint
import com.xzyht.notifyrelay.data.database.migration.parseLegacyPicMap
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray

/**
 * 数据库全部版本迁移定义（v1 → v13）。
 *
 * 平台无关：Room 2.7+ 的 [Migration.migrate] 统一接收 [SQLiteConnection]，
 * Android 与 JVM 目标共用同一套迁移脚本。
 */
object AppDatabaseMigrations {
    /** 按版本顺序排列的全部迁移。 */
    val ALL: Array<Migration>
        get() =
            arrayOf(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
                MIGRATION_8_9,
                MIGRATION_9_10,
                MIGRATION_10_11,
                MIGRATION_11_12,
                MIGRATION_12_13,
                MIGRATION_13_14,
                MIGRATION_14_15,
                MIGRATION_15_16,
                MIGRATION_16_17,
                MIGRATION_17_18,
            )

    private val MIGRATION_1_2 =
        object : Migration(1, 2) {
            override fun migrate(connection: SQLiteConnection) {
                // 1. 创建新表，没有外键约束
                connection.execSQL(
                    """
                CREATE TABLE IF NOT EXISTS notification_records_new (
                    key TEXT PRIMARY KEY NOT NULL,
                    deviceUuid TEXT NOT NULL,
                    packageName TEXT NOT NULL,
                    appName TEXT,
                    title TEXT,
                    text TEXT,
                    time INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL
                )
            """,
                )

                // 2. 创建索引
                connection.execSQL("CREATE INDEX IF NOT EXISTS index_notification_records_new_deviceUuid ON notification_records_new(deviceUuid)")
                connection.execSQL("CREATE INDEX IF NOT EXISTS index_notification_records_new_time ON notification_records_new(time)")
                connection.execSQL("CREATE INDEX IF NOT EXISTS index_notification_records_new_packageName ON notification_records_new(packageName)")

                // 3. 复制数据
                connection.execSQL(
                    """
                INSERT INTO notification_records_new (key, deviceUuid, packageName, appName, title, text, time, createdAt)
                SELECT key, deviceUuid, packageName, appName, title, text, time, createdAt
                FROM notification_records
            """,
                )

                // 4. 删除旧表
                connection.execSQL("DROP TABLE notification_records")

                // 5. 重命名新表
                connection.execSQL("ALTER TABLE notification_records_new RENAME TO notification_records")
            }
        }

    /**
     * 数据库迁移：从版本2到版本3
     * 为super_island_history表添加featureId字段和相关索引
     */
    private val MIGRATION_2_3 =
        object : Migration(2, 3) {
            override fun migrate(connection: SQLiteConnection) {
                // 1. 为super_island_history表添加featureId字段
                connection.execSQL("ALTER TABLE super_island_history ADD COLUMN featureId TEXT")

                // 2. 创建索引
                connection.execSQL("CREATE INDEX IF NOT EXISTS index_super_island_feature_id ON super_island_history(featureId)")
                connection.execSQL("CREATE INDEX IF NOT EXISTS index_super_island_device_feature ON super_island_history(sourceDeviceUuid, featureId)")
            }
        }

    /**
     * 数据库迁移：从版本3到版本4
     * 添加apps表和app_devices表
     */
    private val MIGRATION_3_4 =
        object : Migration(3, 4) {
            override fun migrate(connection: SQLiteConnection) {
                // 1. 创建apps表
                connection.execSQL(
                    """
                CREATE TABLE IF NOT EXISTS apps (
                    packageName TEXT PRIMARY KEY NOT NULL,
                    appName TEXT NOT NULL,
                    isSystemApp INTEGER NOT NULL,
                    iconBytes BLOB,
                    isIconMissing INTEGER NOT NULL,
                    lastUpdated INTEGER NOT NULL
                )
            """,
                )

                // 2. 创建app_devices表
                connection.execSQL(
                    """
                CREATE TABLE IF NOT EXISTS app_devices (
                    packageName TEXT NOT NULL,
                    sourceDevice TEXT NOT NULL,
                    lastUpdated INTEGER NOT NULL,
                    PRIMARY KEY (packageName, sourceDevice),
                    FOREIGN KEY (packageName) REFERENCES apps(packageName) ON DELETE CASCADE
                )
            """,
                )

                // 3. 创建索引
                connection.execSQL("CREATE INDEX IF NOT EXISTS index_app_devices_source_device ON app_devices(sourceDevice)")
            }
        }

    /**
     * 数据库迁移：从版本4到版本5
     * 为通知记录表添加复合索引
     */
    private val MIGRATION_4_5 =
        object : Migration(4, 5) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_notification_records_device_package_time ON notification_records(deviceUuid, packageName, time)",
                )
            }
        }

    /**
     * 数据库迁移：从版本5到版本6
     * 添加超级岛图片去重表与绑定表
     */
    private val MIGRATION_5_6 =
        object : Migration(5, 6) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS super_island_images (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        contentHash TEXT NOT NULL,
                        data TEXT NOT NULL,
                        lastUpdated INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                connection.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_super_island_images_contentHash ON super_island_images(contentHash)",
                )
                connection.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS super_island_image_bindings (
                        packageName TEXT NOT NULL,
                        imageKey TEXT NOT NULL,
                        imageId INTEGER NOT NULL,
                        lastUpdated INTEGER NOT NULL,
                        PRIMARY KEY (packageName, imageKey),
                        FOREIGN KEY (imageId) REFERENCES super_island_images(id) ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_super_island_image_bindings_imageId ON super_island_image_bindings(imageId)",
                )
                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_super_island_image_bindings_packageName ON super_island_image_bindings(packageName)",
                )
                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_super_island_image_bindings_imageKey ON super_island_image_bindings(imageKey)",
                )
            }
        }

    /**
     * 数据库迁移：从版本6到版本7
     * 添加超级岛镜像过滤包名表
     */
    private val MIGRATION_6_7 =
        object : Migration(6, 7) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS super_island_mirror_filters (
                        packageName TEXT PRIMARY KEY NOT NULL,
                        enabled INTEGER NOT NULL DEFAULT 1,
                        lastUpdated INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

    /**
     * 数据库迁移：从版本7到版本8
     * 名单类配置从app_config移出为独立表：
     * - 远程黑名单/白名单（含启用状态）→ black_list_entries / white_list_entries
     * - 本地过滤条目（含启用状态）→ filter_entries
     * - 包名等价组（默认组+自定义组及启用状态）→ package_groups / package_group_items
     * - 超级岛镜像过滤默认包名禁用集 → super_island_mirror_filters 行
     */
    private val MIGRATION_7_8 =
        object : Migration(7, 8) {
            override fun migrate(connection: SQLiteConnection) {
                // 1. 建表（与实体 schema 逐列一致）
                connection.execSQL(
                    "CREATE TABLE IF NOT EXISTS black_list_entries (" +
                        "packageName TEXT NOT NULL, " +
                        "keyword TEXT NOT NULL DEFAULT '', " +
                        "enabled INTEGER NOT NULL DEFAULT 1, " +
                        "PRIMARY KEY (packageName, keyword))",
                )
                connection.execSQL(
                    "CREATE TABLE IF NOT EXISTS white_list_entries (" +
                        "packageName TEXT NOT NULL, " +
                        "keyword TEXT NOT NULL DEFAULT '', " +
                        "enabled INTEGER NOT NULL DEFAULT 1, " +
                        "PRIMARY KEY (packageName, keyword))",
                )
                connection.execSQL(
                    "CREATE TABLE IF NOT EXISTS filter_entries (" +
                        "keyword TEXT NOT NULL DEFAULT '', " +
                        "packageName TEXT NOT NULL DEFAULT '', " +
                        "enabled INTEGER NOT NULL DEFAULT 1, " +
                        "PRIMARY KEY (keyword, packageName))",
                )
                connection.execSQL(
                    "CREATE TABLE IF NOT EXISTS package_groups (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "groupName TEXT NOT NULL, " +
                        "enabled INTEGER NOT NULL DEFAULT 1, " +
                        "isDefault INTEGER NOT NULL DEFAULT 0)",
                )
                connection.execSQL(
                    "CREATE TABLE IF NOT EXISTS package_group_items (" +
                        "groupId INTEGER NOT NULL, " +
                        "packageName TEXT NOT NULL, " +
                        "PRIMARY KEY (groupId, packageName), " +
                        "FOREIGN KEY (groupId) REFERENCES package_groups(id) ON DELETE CASCADE)",
                )
                connection.execSQL("CREATE INDEX IF NOT EXISTS index_package_group_items_groupId ON package_group_items(groupId)")

                // 2. 数据迁移（解析 app_config 旧 JSON 数据写入新表）
                try {
                    migrateRemoteBlackWhiteList(connection, "black_list_entries", "filter_black_list", "filter_black_list_enabled")
                    migrateRemoteBlackWhiteList(connection, "white_list_entries", "filter_white_list", "filter_white_list_enabled")
                    migrateLegacySharedList(connection)
                    migrateLocalFilterEntries(connection)
                    migratePackageGroups(connection)
                    migrateMirrorFilterDefaults(connection)
                } catch (e: Exception) {
                    // 抛出异常以让 Room 回滚整个迁移事务，避免版本被标记为 8 但表为空导致数据静默丢失；
                    // 下次启动会重新尝试迁移（旧数据仍保留在 app_config 中）
                    Logger.e("AppDatabase", "MIGRATION_7_8 名单数据迁移失败，将回滚迁移事务", e)
                    throw e
                }

                // 3. 清理已迁移的旧 key
                val migratedKeys =
                    listOf(
                        "filter_black_list",
                        "filter_black_list_enabled",
                        "filter_white_list",
                        "filter_white_list_enabled",
                        "filter_filter_list",
                        "filter_filter_entries",
                        "filter_enabled_filter_entries",
                        "filter_package_groups",
                        "filter_default_group_enabled",
                        "filter_custom_group_enabled",
                        "general_super_island_mirror_filter_disabled_defaults",
                    )
                migratedKeys.forEach { key ->
                    connection.prepare("DELETE FROM app_config WHERE key = ?").use { statement ->
                        statement.bindText(1, key)
                        statement.step()
                    }
                }
            }
        }

    // ---------- MIGRATION_8_9 辅助方法 ----------

    /**
     * MIGRATION_8_9：设备表退役（uuid/密钥移交 Rust 私有库）
     * - 将 devices 表数据转存到 device_migration 临时表（含 sharedSecret，
     *   供应用层一次性迁移到 Rust 后 DROP）
     * - 删除 devices 表（Room 后续不再管理该表）
     */
    private val MIGRATION_8_9 =
        object : Migration(8, 9) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "CREATE TABLE IF NOT EXISTS device_migration (" +
                        "uuid TEXT NOT NULL PRIMARY KEY, " +
                        "publicKey TEXT NOT NULL DEFAULT '', " +
                        "sharedSecret TEXT NOT NULL DEFAULT '', " +
                        "isAccepted INTEGER NOT NULL DEFAULT 0, " +
                        "displayName TEXT NOT NULL DEFAULT '', " +
                        "lastIp TEXT NOT NULL DEFAULT '', " +
                        "lastPort INTEGER NOT NULL DEFAULT 0, " +
                        "createdAt INTEGER NOT NULL DEFAULT 0, " +
                        "updatedAt INTEGER NOT NULL DEFAULT 0)",
                )
                connection.execSQL(
                    "INSERT OR IGNORE INTO device_migration " +
                        "(uuid, publicKey, sharedSecret, isAccepted, displayName, lastIp, lastPort, createdAt, updatedAt) " +
                        "SELECT uuid, publicKey, sharedSecret, isAccepted, displayName, lastIp, lastPort, createdAt, updatedAt FROM devices",
                )
                connection.execSQL("DROP TABLE IF EXISTS devices")
            }
        }

    // ---------- MIGRATION_7_8 辅助方法 ----------

    private fun readConfigValue(
        connection: SQLiteConnection,
        key: String,
    ): String? =
        connection.prepare("SELECT value FROM app_config WHERE key = ?").use { statement ->
            statement.bindText(1, key)
            if (!statement.step()) return@use null
            if (statement.isNull(0)) null else statement.getText(0)
        }

    private fun parseJsonSet(json: String?): Set<String> {
        if (json.isNullOrBlank()) return emptySet()
        return runCatching {
            Json
                .parseToJsonElement(json)
                .let { it as? JsonArray }
                ?.mapNotNull { it.toString().trim('"') }
                ?.toSet()
                ?: emptySet()
        }.getOrDefault(emptySet())
    }

    /**
     * 解析 JSON 数组字符串为有序 List。
     * 与 parseJsonSet 不同：保留原始顺序，专用于自定义包名组（依赖顺序保证命名一致性）。
     * Set 反序列化时顺序不可靠，会导致迁移后命名与 savePackageGroups 不一致。
     */
    private fun parseJsonList(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            Json
                .parseToJsonElement(json)
                .let { it as? JsonArray }
                ?.map { it.toString().trim('"') }
                ?: emptyList()
        }.getOrDefault(emptyList())
    }

    /** 黑白名单条目 "pkg|keyword" 或 "pkg" 解析为 (包名, 关键词) */
    private fun parseFilterEntry(serialized: String): Pair<String, String> {
        val arr = serialized.split("|", limit = 2)
        return arr[0] to (arr.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "")
    }

    private fun lastInsertRowId(connection: SQLiteConnection): Long =
        connection.prepare("SELECT last_insert_rowid()").use { statement ->
            if (statement.step()) statement.getLong(0) else 0L
        }

    private fun migrateRemoteBlackWhiteList(
        connection: SQLiteConnection,
        table: String,
        listKey: String,
        enabledKey: String,
    ) {
        val list = parseJsonSet(readConfigValue(connection, listKey))
        if (list.isEmpty()) return
        val enabledValue = readConfigValue(connection, enabledKey)
        val enabled = parseJsonSet(enabledValue)
        list.forEach { ser ->
            val (pkg, kw) = parseFilterEntry(ser)
            execSQL(
                connection,
                "INSERT INTO $table (packageName, keyword, enabled) VALUES (?, ?, ?)",
                pkg,
                kw,
                if (enabledValue.isNullOrBlank() || enabled.contains(ser)) 1 else 0,
            )
        }
    }

    /** 遗留共享 filter_filter_list：按当前 filter_mode 并入对应名单表 */
    private fun migrateLegacySharedList(connection: SQLiteConnection) {
        val legacy = parseJsonSet(readConfigValue(connection, "filter_filter_list"))
        if (legacy.isEmpty()) return
        val mode = readConfigValue(connection, "filter_filter_mode") ?: "none"
        val table =
            when (mode) {
                "black" -> "black_list_entries"
                "white" -> "white_list_entries"
                else -> return
            }
        legacy.forEach { ser ->
            val (pkg, kw) = parseFilterEntry(ser)
            execSQL(
                connection,
                "INSERT OR IGNORE INTO $table (packageName, keyword, enabled) VALUES (?, ?, 1)",
                pkg,
                kw,
            )
        }
    }

    private fun migrateLocalFilterEntries(connection: SQLiteConnection) {
        val entries = parseJsonSet(readConfigValue(connection, "filter_filter_entries"))
        if (entries.isEmpty()) return
        val enabledValue = readConfigValue(connection, "filter_enabled_filter_entries")
        val enabled = parseJsonSet(enabledValue)
        entries.forEach { ser ->
            val parts = ser.split("\u001F", limit = 2)
            val kw = parts.getOrNull(0)?.replace("\\u001F", "\u001F") ?: ""
            val pkg = parts.getOrNull(1)?.replace("\\u001F", "\u001F") ?: ""
            execSQL(
                connection,
                "INSERT INTO filter_entries (keyword, packageName, enabled) VALUES (?, ?, ?)",
                kw,
                pkg,
                if (enabledValue.isNullOrBlank() || enabled.contains(ser)) 1 else 0,
            )
        }
    }

    /** 包名等价组：默认组（常量）+ 自定义组 → package_groups / package_group_items */
    private fun migratePackageGroups(connection: SQLiteConnection) {
        // 默认组
        val defaultEnabled =
            (readConfigValue(connection, "filter_default_group_enabled") ?: "1,1,1")
                .split(",")
                .map { it == "1" }
        FilterConfigDefaults.defaultPackageGroups.forEachIndexed { idx, pkgs ->
            val enabled = defaultEnabled.getOrNull(idx) ?: true
            execSQL(
                connection,
                "INSERT INTO package_groups (groupName, enabled, isDefault) VALUES (?, ?, 1)",
                "默认组${idx + 1}",
                if (enabled) 1 else 0,
            )
            val groupId = lastInsertRowId(connection)
            pkgs.forEach { pkg ->
                execSQL(
                    connection,
                    "INSERT INTO package_group_items (groupId, packageName) VALUES (?, ?)",
                    groupId,
                    pkg,
                )
            }
        }
        // 自定义组（使用 parseJsonList 保留 JSON 数组顺序，避免 Set 反序列化导致命名错位）
        val customRaw = parseJsonList(readConfigValue(connection, "filter_package_groups"))
        val customEnabled =
            (readConfigValue(connection, "filter_custom_group_enabled") ?: "")
                .split(",")
                .filter { it.isNotBlank() }
                .map { it == "1" }
        customRaw.forEachIndexed { idx, groupStr ->
            val pkgs = groupStr.split("|").map { it.trim() }.filter { it.isNotBlank() }
            if (pkgs.isEmpty()) return@forEachIndexed
            val enabled = customEnabled.getOrNull(idx) ?: true
            execSQL(
                connection,
                "INSERT INTO package_groups (groupName, enabled, isDefault) VALUES (?, ?, 0)",
                "自定义组${idx + 1}",
                if (enabled) 1 else 0,
            )
            val groupId = lastInsertRowId(connection)
            pkgs.forEach { pkg ->
                execSQL(
                    connection,
                    "INSERT INTO package_group_items (groupId, packageName) VALUES (?, ?)",
                    groupId,
                    pkg,
                )
            }
        }
    }

    /**
     * MIGRATION_9_10：`super_island_history.picMap` 的 JSON 列拆为关联表。
     *
     * 旧列把「图片键 → 图片 id」塞进一个 JSON 字符串：无法建索引、无法查询、外键管不到，
     * 目录列表还得整列读出来才能知道有几张图。新表每行一条引用，图片原文仍在
     * `super_island_images`，同内容图片跨条目共用。
     *
     * 只搬运指向已存在图片行的引用：旧列里可能残留非数字值（更早版本直接存 URL 或 data URI），
     * 那些值没有对应图片行，搬过去会破坏外键，因此在迁移中丢弃。
     *
     * 列不能直接 DROP：Room 的版本校验按建表语句比对，`ALTER TABLE ... DROP COLUMN` 留下的
     * 表结构与注解声明对不上，因此按「建新表、搬数据、换名」重建。
     *
     * 顺序是硬要求：先把 `picMap` 读进内存再重建表；若先建关联表再 DROP 旧表，
     * SQLite 的隐式删除会顺着外键把刚搬好的引用级联删掉。
     */
    private val MIGRATION_9_10 =
        object : Migration(9, 10) {
            override fun migrate(connection: SQLiteConnection) {
                // 1. 读出旧图片映射。历史上限 600 条，整批放内存不会失控
                val oldPicMaps = mutableListOf<Pair<Long, Map<String, String>>>()
                connection.forEachRow("SELECT id, picMap FROM super_island_history") { row ->
                    val historyId = row.getLong(0)
                    val raw = if (row.isNull(1)) null else row.getText(1)
                    oldPicMaps.add(historyId to parseLegacyPicMap(raw))
                }

                // 2. 重建历史表：新结构不含 picMap
                connection.execSQL(
                    "CREATE TABLE IF NOT EXISTS super_island_history_new (" +
                        "id INTEGER NOT NULL, " +
                        "sourceDeviceUuid TEXT, " +
                        "originalPackage TEXT, " +
                        "mappedPackage TEXT, " +
                        "appName TEXT, " +
                        "title TEXT, " +
                        "text TEXT, " +
                        "paramV2Raw TEXT, " +
                        "rawPayload TEXT, " +
                        "featureId TEXT, " +
                        "PRIMARY KEY (id))",
                )
                connection.execSQL(
                    "INSERT INTO super_island_history_new " +
                        "(id, sourceDeviceUuid, originalPackage, mappedPackage, appName, title, text, paramV2Raw, rawPayload, featureId) " +
                        "SELECT id, sourceDeviceUuid, originalPackage, mappedPackage, appName, title, text, paramV2Raw, rawPayload, featureId " +
                        "FROM super_island_history",
                )
                connection.execSQL("DROP TABLE super_island_history")
                connection.execSQL("ALTER TABLE super_island_history_new RENAME TO super_island_history")

                // 索引随旧表一起丢弃，按实体声明重建
                connection.execSQL("CREATE INDEX IF NOT EXISTS index_super_island_feature_id ON super_island_history(featureId)")
                connection.execSQL("CREATE INDEX IF NOT EXISTS index_super_island_device_feature ON super_island_history(sourceDeviceUuid, featureId)")

                // 3. 建关联表并回填
                connection.execSQL(
                    "CREATE TABLE IF NOT EXISTS super_island_history_images (" +
                        "historyId INTEGER NOT NULL, " +
                        "imageKey TEXT NOT NULL, " +
                        "imageId INTEGER NOT NULL, " +
                        "PRIMARY KEY (historyId, imageKey), " +
                        "FOREIGN KEY (historyId) REFERENCES super_island_history(id) ON DELETE CASCADE, " +
                        "FOREIGN KEY (imageId) REFERENCES super_island_images(id) ON DELETE CASCADE)",
                )
                connection.execSQL("CREATE INDEX IF NOT EXISTS index_super_island_history_images_historyId ON super_island_history_images(historyId)")
                connection.execSQL("CREATE INDEX IF NOT EXISTS index_super_island_history_images_imageId ON super_island_history_images(imageId)")

                for ((historyId, picMap) in oldPicMaps) {
                    for ((key, value) in picMap) {
                        val imageId = value.toLongOrNull() ?: continue
                        if (imageId <= 0) continue
                        execSQL(
                            connection,
                            "INSERT OR IGNORE INTO super_island_history_images (historyId, imageKey, imageId) VALUES (?, ?, ?)",
                            historyId,
                            key,
                            imageId,
                        )
                    }
                }
            }
        }

    /**
     * MIGRATION_10_11：新增 file_transfer_history 表。
     *
     * 只建表：文件传输历史从本版本起才有记录，旧数据没有可搬运的来源。
     * 建表语句与 [com.xzyht.notifyrelay.data.database.entity.FileTransferHistoryEntity] 的注解声明逐列对应，
     * Room 的版本校验按建表语句比对，列序与索引名都必须一致。
     */
    private val MIGRATION_10_11 =
        object : Migration(10, 11) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "CREATE TABLE IF NOT EXISTS file_transfer_history (" +
                        "id INTEGER NOT NULL, " +
                        "xid INTEGER NOT NULL, " +
                        "peerName TEXT NOT NULL, " +
                        "direction TEXT NOT NULL, " +
                        "kind TEXT NOT NULL, " +
                        "fileName TEXT NOT NULL, " +
                        "sizeBytes INTEGER NOT NULL, " +
                        "state TEXT NOT NULL, " +
                        "errorCode TEXT, " +
                        "path TEXT, " +
                        "startedAt INTEGER NOT NULL, " +
                        "PRIMARY KEY (id))",
                )
                connection.execSQL("CREATE INDEX IF NOT EXISTS index_file_transfer_history_xid ON file_transfer_history(xid)")
                connection.execSQL("CREATE INDEX IF NOT EXISTS index_file_transfer_history_time ON file_transfer_history(startedAt)")
            }
        }

    /**
     * MIGRATION_11_12：文件传输历史补记已传字节数。
     *
     * 只加列：旧行没有已传字节的观测值，默认 0 表示「未记录」，
     * 界面据此只显示总量；新写入的行给出真实的 done/size 比例。
     */
    private val MIGRATION_11_12 =
        object : Migration(11, 12) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE file_transfer_history ADD COLUMN doneBytes INTEGER NOT NULL DEFAULT 0")
            }
        }

    /**
     * MIGRATION_12_13：文件传输历史的主键改为自增。
     *
     * 原主键复用 core 的 xid，而 core 每次启动都从 1 重新分配，重启后的第一笔传输会与
     * 历史里的旧行同 id。SQLite 无法就地改写主键，因此整表重建：建同构新表（自增主键、
     * doneBytes 不带默认值）→ 搬数据（id 重新分配，xid 留作普通列）→ 删旧表 → 改名 → 补索引。
     * 旧行按 startedAt 顺序搬运，使新 id 与时间先后一致。
     */
    private val MIGRATION_12_13 =
        object : Migration(12, 13) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "CREATE TABLE IF NOT EXISTS file_transfer_history_new (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "xid INTEGER NOT NULL, " +
                        "peerName TEXT NOT NULL, " +
                        "direction TEXT NOT NULL, " +
                        "kind TEXT NOT NULL, " +
                        "fileName TEXT NOT NULL, " +
                        "sizeBytes INTEGER NOT NULL, " +
                        "doneBytes INTEGER NOT NULL, " +
                        "state TEXT NOT NULL, " +
                        "errorCode TEXT, " +
                        "path TEXT, " +
                        "startedAt INTEGER NOT NULL)",
                )
                connection.execSQL(
                    "INSERT INTO file_transfer_history_new " +
                        "(xid, peerName, direction, kind, fileName, sizeBytes, doneBytes, " +
                        "state, errorCode, path, startedAt) " +
                        "SELECT xid, peerName, direction, kind, fileName, sizeBytes, doneBytes, " +
                        "state, errorCode, path, startedAt FROM file_transfer_history " +
                        "ORDER BY startedAt ASC, id ASC",
                )
                connection.execSQL("DROP TABLE file_transfer_history")
                connection.execSQL("ALTER TABLE file_transfer_history_new RENAME TO file_transfer_history")
                connection.execSQL("CREATE INDEX IF NOT EXISTS index_file_transfer_history_xid ON file_transfer_history(xid)")
                connection.execSQL("CREATE INDEX IF NOT EXISTS index_file_transfer_history_time ON file_transfer_history(startedAt)")
            }
        }

    /**
     * MIGRATION_16_17：回收超级岛历史中已无引用的图片。
     *
     * 图片按内容哈希只存一行，存活条件是被历史引用。此前历史行合并与裁剪都不回收图片，
     * 存量里绝大部分图片已无任何引用（实测 598 张中 557 张无主，占用约 26 MB）。
     *
     * 判定只看历史关联表：包名绑定记录的是「包名 + 图片键」最近一次取值，
     * 不是所有权凭证，参与判定会让过期图片永久驻留。
     *
     */
    private val MIGRATION_16_17 =
        object : Migration(16, 17) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "DELETE FROM super_island_images WHERE NOT EXISTS (" +
                        "SELECT 1 FROM super_island_history_images AS b " +
                        "WHERE b.imageId = super_island_images.id)",
                )
            }
        }

    /**
     * MIGRATION_15_16：为超级岛历史补事件指纹列，并按指纹重新归并存量。
     *
     * 指纹口径见 [SuperIslandContentFingerprint]：参数中的进度、
     * 计时误差等随活动推进的字段先归一化，因此「进度从 40% 走到 60%」的连续上报属于同一事件。
     * 上一版迁移按参数原文归并，进度式记录仍会残留多条，本迁移按新口径再收敛一次。
     *
     * 图片引用显式清理而不依赖外键级联：迁移期间外键开关不由本脚本保证。
     */
    private val MIGRATION_15_16 =
        object : Migration(15, 16) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE super_island_history ADD COLUMN contentFingerprint TEXT")

                // 逐行回填指纹：内存中保留 id → 指纹，供随后的归并判定
                val fingerprintById = mutableMapOf<Long, String>()
                connection.forEachRow(
                    "SELECT id, sourceDeviceUuid, originalPackage, mappedPackage, featureId, title, text, paramV2Raw FROM super_island_history",
                ) { row ->
                    fun optionalText(index: Int): String? = if (row.isNull(index)) null else row.getText(index)
                    val fingerprint =
                        SuperIslandContentFingerprint.of(
                            sourceDeviceUuid = optionalText(1),
                            originalPackage = optionalText(2),
                            mappedPackage = optionalText(3),
                            featureId = optionalText(4),
                            title = optionalText(5),
                            text = optionalText(6),
                            paramV2Raw = optionalText(7),
                        )
                    fingerprintById[row.getLong(0)] = fingerprint
                }

                // 同一指纹只保留最新一行（id 最大即时刻最近）
                val keepIds = mutableMapOf<String, Long>()
                for ((id, fingerprint) in fingerprintById) {
                    val kept = keepIds[fingerprint]
                    if (kept == null || id > kept) keepIds[fingerprint] = id
                }
                val keptSet = keepIds.values.toSet()
                for (id in fingerprintById.keys) {
                    if (id in keptSet) {
                        execSQL(connection, "UPDATE super_island_history SET contentFingerprint = ? WHERE id = ?", fingerprintById[id], id)
                    } else {
                        execSQL(connection, "DELETE FROM super_island_history WHERE id = ?", id)
                    }
                }
                connection.execSQL(
                    "DELETE FROM super_island_history_images WHERE historyId NOT IN (SELECT id FROM super_island_history)",
                )
                connection.execSQL("CREATE INDEX IF NOT EXISTS index_super_island_content_fingerprint ON super_island_history(contentFingerprint)")
            }
        }

    /**
     * MIGRATION_14_15：清理超级岛历史的同内容重复行。
     *
     * 写入侧此前对每次上报都新增一行，周期性重发的岛（天气预警等）内容不变却占满留存额度：
     * 实测一个分组 568 行只对应 7 种内容。这里按「来源设备 + 包名 + 特征 ID + 标题 + 正文 + 参数」
     * 归并，只保留每组最新一行。
     *
     * 分组键用 `IS` 而非 `=`：列可为 null，`IS` 才能让两侧的 null 互相匹配。
     *
     * 图片引用显式清理而不依赖外键级联：迁移期间外键开关不由本脚本保证，
     * 残留引用会让图片表与历史表脱节。
     */
    private val MIGRATION_14_15 =
        object : Migration(14, 15) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "DELETE FROM super_island_history WHERE id NOT IN (" +
                        "SELECT MAX(id) FROM super_island_history " +
                        "GROUP BY sourceDeviceUuid, originalPackage, mappedPackage, featureId, title, text, paramV2Raw)",
                )
                connection.execSQL(
                    "DELETE FROM super_island_history_images " +
                        "WHERE historyId NOT IN (SELECT id FROM super_island_history)",
                )
            }
        }

    /**
     * MIGRATION_13_14：超级岛历史补分组键索引。
     *
     * 分组统计、组内分页与按组删除都按「mappedPackage 优先、originalPackage 兜底」定位分组，
     * 没有索引时每次都是一次全表扫描。只加索引，不改列与数据。
     */
    private val MIGRATION_13_14 =
        object : Migration(13, 14) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("CREATE INDEX IF NOT EXISTS index_super_island_mapped_package_id ON super_island_history(mappedPackage, id)")
                connection.execSQL("CREATE INDEX IF NOT EXISTS index_super_island_original_package_id ON super_island_history(originalPackage, id)")
            }
        }

    /**
     * MIGRATION_17_18：删除已迁入类型化 Preferences DataStore 的 app_config 表，
     * 并为通知记录增加分组键列 groupPackage 与索引。
     *
     * groupPackage 的初值取 packageName（恒等映射）；应用启动后由通知分组映射刷新按当前包名等价组回填。
     * app_config 的键值已由启动流程中的 PreferenceMigration 读取；表存在与否不再影响启动。
     */
    private val MIGRATION_17_18 =
        object : Migration(17, 18) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("DROP TABLE IF EXISTS app_config")
                connection.execSQL("ALTER TABLE notification_records ADD COLUMN groupPackage TEXT NOT NULL DEFAULT ''")
                connection.execSQL("UPDATE notification_records SET groupPackage = packageName WHERE groupPackage = ''")
                connection.execSQL("CREATE INDEX IF NOT EXISTS index_notification_records_deviceUuid_groupPackage_time ON notification_records(deviceUuid, groupPackage, time)")
            }
        }

    /** 镜像过滤默认包名禁用集 → super_island_mirror_filters 行 */
    private fun migrateMirrorFilterDefaults(connection: SQLiteConnection) {
        val disabled =
            (readConfigValue(connection, "general_super_island_mirror_filter_disabled_defaults") ?: "")
                .split(",")
                .filter { it.isNotBlank() }
                .toSet()
        val now = System.currentTimeMillis()
        FilterConfigDefaults.defaultMirrorPackages.forEach { pkg ->
            execSQL(
                connection,
                "INSERT OR IGNORE INTO super_island_mirror_filters (packageName, enabled, lastUpdated) VALUES (?, ?, ?)",
                pkg,
                if (disabled.contains(pkg)) 0 else 1,
                now,
            )
        }
    }
}

/** 绑定位置参数并执行一条不返回结果的 SQL。 */
private fun execSQL(
    connection: SQLiteConnection,
    sql: String,
    vararg args: Any?,
) {
    connection.prepare(sql).use { statement ->
        args.forEachIndexed { index, value ->
            val position = index + 1
            when (value) {
                null -> statement.bindNull(position)
                is String -> statement.bindText(position, value)
                is Int -> statement.bindLong(position, value.toLong())
                is Long -> statement.bindLong(position, value)
                is Boolean -> statement.bindLong(position, if (value) 1L else 0L)
                is Double -> statement.bindDouble(position, value)
                is ByteArray -> statement.bindBlob(position, value)
                else -> statement.bindText(position, value.toString())
            }
        }
        statement.step()
    }
}

/** 逐行遍历查询结果。 */
private inline fun SQLiteConnection.forEachRow(
    sql: String,
    noinline action: (androidx.sqlite.SQLiteStatement) -> Unit,
) {
    prepare(sql).use { statement ->
        while (statement.step()) action(statement)
    }
}
