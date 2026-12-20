package com.xzyht.notifyrelay.data.database.repository

import androidx.room.execSQL
import androidx.room.useReaderConnection
import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteException
import com.xzyht.notifyrelay.data.database.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 设备表退役迁移临时表访问：读取、删除与丢弃 `device_migration` 行。
 *
 * 临时表由 MIGRATION_8_9 从旧 devices 表搬出，应用层一次性迁移到 Rust 私有库后清理。
 */
class DeviceMigrationRepository(
    private val database: AppDatabase,
) {
    /**
     * 读取旧 devices 表迁移出的设备行（应用层一次性迁移至 Rust 库后清理）。
     *
     * 幂等：表已被前述迁移 DROP 时返回空列表（二次启动不再报错）。
     */
    suspend fun queryDeviceMigrationRows(): List<DeviceMigrationRow> =
        withContext(Dispatchers.IO) {
            val rows = mutableListOf<DeviceMigrationRow>()
            try {
                database.useReaderConnection { connection ->
                    connection
                        .usePrepared(
                            "SELECT uuid, publicKey, sharedSecret, isAccepted, displayName, lastIp, lastPort FROM device_migration",
                        ) { statement ->
                            while (statement.step()) {
                                rows.add(
                                    DeviceMigrationRow(
                                        uuid = statement.getText(0),
                                        publicKey = statement.getText(1),
                                        sharedSecret = statement.getText(2),
                                        isAccepted = statement.getInt(3) != 0,
                                        displayName = statement.getText(4),
                                        lastIp = statement.getText(5),
                                        lastPort = statement.getInt(6),
                                    ),
                                )
                            }
                        }
                }
            } catch (e: SQLiteException) {
                // 仅表不存在视为幂等（迁移已完成，返回空）；
                // 其他查询失败必须抛出，由调用方暂缓清理旧存储并在下次启动重试，
                // 否则迁移会被静默跳过导致密钥永久丢失
                if (!e.isNoSuchTable()) {
                    throw e
                }
            }
            rows
        }

    /**
     * 删除指定 UUID 的设备迁移行（设备在迁移前被移除时）。
     *
     * 幂等：表已被前述迁移 DROP 时忽略（二次启动/删除设备不再崩溃）。
     */
    suspend fun deleteDeviceMigrationByUuid(uuid: String) {
        withContext(Dispatchers.IO) {
            try {
                database.useWriterConnection { connection ->
                    connection
                        .usePrepared("DELETE FROM device_migration WHERE uuid = ?") { statement ->
                            statement.bindText(1, uuid)
                            statement.step()
                        }
                }
            } catch (e: SQLiteException) {
                // 仅忽略 "no such table" 错误（表不存在：迁移已完成），其他错误重新抛出
                if (!e.isNoSuchTable()) {
                    throw e
                }
            }
        }
    }

    /** 迁移完成后丢弃临时表。 */
    suspend fun dropDeviceMigrationTable() {
        withContext(Dispatchers.IO) {
            database.useWriterConnection { connection ->
                connection.execSQL("DROP TABLE IF EXISTS device_migration")
            }
        }
    }

    /** 判断是否为「表不存在」错误：迁移已完成后访问临时表属幂等场景。 */
    private fun SQLiteException.isNoSuchTable(): Boolean = message?.contains("no such table", ignoreCase = true) == true
}

/** 旧 devices 表迁移行（MIGRATION_8_9 → device_migration 临时表） */
data class DeviceMigrationRow(
    val uuid: String,
    val publicKey: String,
    val sharedSecret: String,
    val isAccepted: Boolean,
    val displayName: String,
    val lastIp: String,
    val lastPort: Int,
)
