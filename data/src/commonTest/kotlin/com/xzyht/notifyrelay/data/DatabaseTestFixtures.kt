package com.xzyht.notifyrelay.data

import androidx.room.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.xzyht.notifyrelay.data.database.AppDatabase
import com.xzyht.notifyrelay.data.database.AppDatabaseMigrations
import com.xzyht.notifyrelay.data.database.dao.NotificationRecordDao
import com.xzyht.notifyrelay.data.database.dao.SuperIslandHistoryDao
import com.xzyht.notifyrelay.data.database.dao.SuperIslandImageDao
import com.xzyht.notifyrelay.data.database.repository.SuperIslandHistoryRepository
import kotlinx.coroutines.Dispatchers

/*
 * 数据层测试的内存库与 SQL 断言辅助。
 *
 * 建库参数（驱动程序、迁移、查询调度器）在各用例间必须一致：任何一处不同都会让
 * 迁移用例验证的不再是同一个 schema。执行与取值走 exec / scalar，避免各用例
 * 各写一遍 prepare(...).use { it.step() }。
 */

/** 当前 schema 的内存库，带全部迁移。 */
fun newInMemoryDatabase(): AppDatabase = createInMemoryAppDatabase()

/** 对平台构造的 Room Builder 统一施加测试建库参数。 */
internal fun RoomDatabase.Builder<AppDatabase>.configureForTest(): AppDatabase =
    this
        .setDriver(BundledSQLiteDriver())
        .addMigrations(*AppDatabaseMigrations.ALL)
        .setQueryCoroutineContext(Dispatchers.Unconfined)
        .build()

/** 测试用通知记录 DAO 及其所属内存库。 */
class NotificationRecordTestDb {
    private val database = newInMemoryDatabase()
    val dao: NotificationRecordDao = database.notificationRecordDao()
}

/** 测试用超级岛历史/图片 DAO、编排仓储及其所属内存库。 */
class SuperIslandHistoryTestDb {
    private val database = newInMemoryDatabase()
    val historyDao: SuperIslandHistoryDao = database.superIslandHistoryDao()
    val imageDao: SuperIslandImageDao = database.superIslandImageDao()
    val repository = SuperIslandHistoryRepository(historyDao, imageDao)
}

/** 执行一条无返回值的 SQL。 */
fun SQLiteConnection.exec(sql: String) {
    prepare(sql).use { it.step() }
}

/** 取首行首列的整数。 */
fun SQLiteConnection.scalar(sql: String): Long =
    prepare(sql).use {
        it.step()
        it.getLong(0)
    }
