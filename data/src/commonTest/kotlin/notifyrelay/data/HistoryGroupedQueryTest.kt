package notifyrelay.data

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import notifyrelay.data.database.AppDatabase
import notifyrelay.data.database.AppDatabaseMigrations
import notifyrelay.data.database.entity.NotificationRecordEntity
import notifyrelay.data.database.entity.SuperIslandHistoryEntity
import notifyrelay.data.database.repository.DatabaseRepository
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * 历史列表的分组查询契约。
 *
 * 列表按分组展示时只需要每组头部条目与组内总数，因此仓储提供两类查询：
 * 一次性取回全部分组头部（含组内总数与组内序号），以及按分组取整组条目。
 * 本用例锁定键的选择、条目顺序与总数口径。
 */
class HistoryGroupedQueryTest {
    @Test
    fun notificationPreviewsCarryPackageTotalAndRowIndex() =
        runBlocking {
            val repository = DatabaseRepository(newDatabase())
            repository.saveNotifications(
                listOf(
                    record(key = "a1", packageName = "com.a", time = 100),
                    record(key = "a2", packageName = "com.a", time = 200),
                    record(key = "a3", packageName = "com.a", time = 300),
                    record(key = "a4", packageName = "com.a", time = 400),
                    record(key = "b1", packageName = "com.b", time = 500),
                ),
            )

            val previews = repository.getNotificationPreviewsByDevice(DEVICE, perPackageLimit = 2)
            val byPackage = previews.groupBy { it.record.packageName }

            // 每个包名最多返回头部条数，总条数由窗口函数给出
            assertEquals(2, byPackage.getValue("com.a").size)
            assertEquals(4, byPackage.getValue("com.a").first().packageTotal)
            assertEquals(1, byPackage.getValue("com.b").first().packageTotal)
            // 组内序号按时间倒序从 1 起算
            assertEquals(listOf(1, 2), byPackage.getValue("com.a").map { it.rowIndex })
        }

    @Test
    fun notificationGroupPageReturnsWholeGroupInTimeOrder() =
        runBlocking {
            val repository = DatabaseRepository(newDatabase())
            repository.saveNotifications(
                listOf(
                    record(key = "a1", packageName = "com.a", time = 100),
                    record(key = "a2", packageName = "com.a", time = 300),
                    record(key = "a3", packageName = "com.a", time = 200),
                    record(key = "b1", packageName = "com.b", time = 400),
                ),
            )

            val entries = repository.getNotificationsByPackagesPage(DEVICE, listOf("com.a"), limit = 10, offset = 0)
            assertEquals(listOf("a2", "a3", "a1"), entries.map { it.key })
        }

    @Test
    fun superIslandGroupKeyPrefersMappedPackageAndFallsBackToUnknown() =
        runBlocking {
            val repository = DatabaseRepository(newDatabase())
            repository.saveSuperIslandHistory(history(id = 1, originalPackage = "com.raw", mappedPackage = "com.mapped"))
            repository.saveSuperIslandHistory(history(id = 2, originalPackage = "com.raw2", mappedPackage = null))
            repository.saveSuperIslandHistory(history(id = 3, originalPackage = null, mappedPackage = null))

            val previews = repository.getSuperIslandHistoryPreviews(perGroupLimit = 3)
            val groups = previews.map { it.groupPackage }.toSet()

            // 有映射用映射；无映射退到原始包名；两者皆空归入未知组
            assertEquals(setOf("com.mapped", "com.raw2", UNKNOWN_PACKAGE_LABEL), groups)
            assertEquals(1, previews.first { it.groupPackage == UNKNOWN_PACKAGE_LABEL }.groupTotal)
        }

    @Test
    fun superIslandGroupPageMatchesGroupKey() =
        runBlocking {
            val repository = DatabaseRepository(newDatabase())
            repository.saveSuperIslandHistory(history(id = 10, originalPackage = "com.raw", mappedPackage = "com.mapped"))
            repository.saveSuperIslandHistory(history(id = 11, originalPackage = "com.mapped", mappedPackage = null))
            repository.saveSuperIslandHistory(history(id = 12, originalPackage = "com.other", mappedPackage = "com.other"))

            val entries = repository.getSuperIslandHistoryGroupPage("com.mapped", limit = 10, offset = 0)

            // 映射包名与原始包名都落到同一组，组内按 id 倒序；其他组不混入
            assertEquals(listOf(11L, 10L), entries.map { it.id })
        }

    @Test
    fun superIslandDeleteByGroupRemovesOnlyThatGroup() =
        runBlocking {
            val repository = DatabaseRepository(newDatabase())
            repository.saveSuperIslandHistory(history(id = 20, originalPackage = "com.keep", mappedPackage = null))
            repository.saveSuperIslandHistory(history(id = 21, originalPackage = null, mappedPackage = null))

            repository.deleteSuperIslandHistoryByGroup(null)

            assertEquals(1, repository.getSuperIslandHistoryCount())
            assertEquals(20L, repository.getSuperIslandHistoryGroupPage("com.keep", limit = 10, offset = 0).single().id)
        }

    @Test
    fun notificationPreviewsKeepHeadPerPackageWithoutDuplicatingTotals() =
        runBlocking {
            val repository = DatabaseRepository(newDatabase())
            repository.saveNotifications(
                (1..5).map { index -> record(key = "a$index", packageName = "com.a", time = index.toLong()) } +
                    (1..2).map { index -> record(key = "b$index", packageName = "com.b", time = 10L + index) },
            )

            val previews = repository.getNotificationPreviewsByDevice(DEVICE, perPackageLimit = 3)
            val byPackage = previews.groupBy { it.record.packageName }

            // 头部条数与组内总数是两个口径：头部截断，总数为全量
            assertEquals(3, byPackage.getValue("com.a").size)
            assertEquals(
                5,
                byPackage
                    .getValue("com.a")
                    .map { it.packageTotal }
                    .distinct()
                    .single(),
            )
            assertEquals(listOf("a5", "a4", "a3"), byPackage.getValue("com.a").sortedBy { it.rowIndex }.map { it.record.key })
            assertEquals(
                2,
                byPackage
                    .getValue("com.b")
                    .map { it.packageTotal }
                    .distinct()
                    .single(),
            )
        }

    /** 当前 schema 的内存库。 */
    private fun newDatabase(): AppDatabase =
        Room
            .inMemoryDatabaseBuilder<AppDatabase>()
            .setDriver(BundledSQLiteDriver())
            .addMigrations(*AppDatabaseMigrations.ALL)
            .setQueryCoroutineContext(Dispatchers.Unconfined)
            .build()

    private fun record(
        key: String,
        packageName: String,
        time: Long,
    ): NotificationRecordEntity =
        NotificationRecordEntity(
            key = key,
            deviceUuid = DEVICE,
            packageName = packageName,
            appName = packageName,
            title = key,
            text = key,
            time = time,
        )

    private fun history(
        id: Long,
        originalPackage: String?,
        mappedPackage: String?,
    ): SuperIslandHistoryEntity =
        SuperIslandHistoryEntity(
            id = id,
            originalPackage = originalPackage,
            mappedPackage = mappedPackage,
            appName = originalPackage ?: mappedPackage,
            title = "title-$id",
        )

    private companion object {
        /** 本机设备键。 */
        const val DEVICE = "local"

        /** 无包名条目的分组标签。 */
        const val UNKNOWN_PACKAGE_LABEL = "(未知应用)"
    }
}
