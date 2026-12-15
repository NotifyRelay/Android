package com.xzyht.notifyrelay.data

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.xzyht.notifyrelay.data.database.AppDatabaseMigrations
import com.xzyht.notifyrelay.data.database.entity.SuperIslandHistoryEntity
import com.xzyht.notifyrelay.data.database.history.SuperIslandHistoryStore
import com.xzyht.notifyrelay.data.database.migration.execSQL
import com.xzyht.notifyrelay.data.database.repository.DatabaseRepository
import com.xzyht.notifyrelay.domain.feature.notification.history.SuperIslandHistoryContent
import com.xzyht.notifyrelay.domain.feature.notification.history.SuperIslandHistoryEntry
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * 超级岛历史图片引用的存取契约。
 *
 * 图片不再以 JSON 塞进 `super_island_history` 的一列，而是按（条目, 图片键）落到
 * `super_island_history_images`。这里锁定两类事实：日常存取的往返，以及 v9→v10 迁移
 * 是否真的搬走了旧列并保留了数据。
 */
class SuperIslandHistoryImageBindingTest {
    @Test
    fun picMapRoundTripsThroughBindingTable() =
        runBlocking {
            val database = newInMemoryDatabase()
            val assembly = DatabaseRepository(database)
            val repository = assembly.superIslandHistoryRepository
            repository.saveSuperIslandHistory(historyEntry(id = 1, picMap = mapOf("miui.focus.pic_cover" to "data:image/png;base64,AAA")))

            val loaded = repository.getSuperIslandHistoryById(1)
            assertNotNull(loaded)
            assertEquals(1, loaded.picMap.size)
            val imageId = loaded.picMap.getValue("miui.focus.pic_cover").toLongOrNull()
            assertNotNull(imageId)
            assertEquals("data:image/png;base64,AAA", assembly.superIslandImageDao.getImageDataById(imageId))
            database.close()
        }

    @Test
    fun identicalImageIsStoredOnce() =
        runBlocking {
            val database = newInMemoryDatabase()
            val repository = DatabaseRepository(database).superIslandHistoryRepository
            val same = "data:image/png;base64,SHARED"

            repository.saveSuperIslandHistory(historyEntry(id = 1, picMap = mapOf("a" to same)))
            repository.saveSuperIslandHistory(historyEntry(id = 2, picMap = mapOf("b" to same)))

            val first = repository.getSuperIslandHistoryById(1)?.picMap?.get("a")
            val second = repository.getSuperIslandHistoryById(2)?.picMap?.get("b")
            assertNotNull(first)
            assertEquals(first, second)
            database.close()
        }

    @Test
    fun savingWithoutImagesClearsPreviousBindings() =
        runBlocking {
            val database = newInMemoryDatabase()
            val repository = DatabaseRepository(database).superIslandHistoryRepository

            repository.saveSuperIslandHistory(historyEntry(id = 1, picMap = mapOf("a" to "data:image/png;base64,OLD")))
            repository.saveSuperIslandHistory(historyEntry(id = 1, picMap = emptyMap()))

            val loaded = repository.getSuperIslandHistoryById(1)
            assertNotNull(loaded)
            assertTrue(loaded.picMap.isEmpty())
            database.close()
        }

    /**
     * v9→v10：`picMap` 列必须消失，历史行必须原样保留，能对上图片行的引用必须搬进关联表。
     *
     * 直接调用迁移函数而不是整库打开：Room 的版本校验会比对全部实体，而本用例只关心
     * 这两张表的结构与数据搬运。
     */
    @Test
    fun migrationDropsPicMapColumnAndCarriesBindings() {
        val driver = BundledSQLiteDriver()
        val connection: SQLiteConnection = driver.open(":memory:")
        connection.use { c ->
            c.exec("CREATE TABLE super_island_history (id INTEGER NOT NULL PRIMARY KEY, sourceDeviceUuid TEXT, originalPackage TEXT, mappedPackage TEXT, appName TEXT, title TEXT, text TEXT, paramV2Raw TEXT, picMap TEXT NOT NULL, rawPayload TEXT, featureId TEXT)")
            c.exec("CREATE TABLE super_island_images (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, contentHash TEXT NOT NULL, data TEXT NOT NULL, lastUpdated INTEGER NOT NULL)")
            c.exec("INSERT INTO super_island_images (id, contentHash, data, lastUpdated) VALUES (7, 'h7', 'data:image/png;base64,SEVEN', 1)")
            c.exec("INSERT INTO super_island_history (id, title, picMap) VALUES (10, 'kept', '{\"cover\":\"7\"}')")
            c.exec("INSERT INTO super_island_history (id, title, picMap) VALUES (11, 'no-image', '{\"cover\":\"https://example.com/a.png\"}')")

            val migration = AppDatabaseMigrations.ALL.first { it.startVersion == 9 && it.endVersion == 10 }
            migration.migrate(c)

            assertTrue(columnNames(c).none { it == "picMap" })
            assertEquals(2, c.scalarLong("SELECT COUNT(*) FROM super_island_history"))
            assertEquals("kept", c.scalarString("SELECT title FROM super_island_history WHERE id = 10"))
            assertEquals(1L, c.scalarLong("SELECT COUNT(*) FROM super_island_history_images"))
            assertEquals(7L, c.scalarLong("SELECT imageId FROM super_island_history_images WHERE historyId = 10"))
        }
    }

    /**
     * 图片按引用存活：同内容只存一行，历史不再引用后即被回收。
     *
     * 这是引用计数口径——图片是历史条目的一部分，历史行合并、删除或裁剪后，
     * 无主的图片必须随之消失，否则图片本体会长期占用存储。
     */
    @Test
    fun imageIsReclaimedWhenNoHistoryReferencesIt() =
        runBlocking {
            val db = SuperIslandHistoryTestDb()
            val repository = db.repository
            val shared = "data:image/png;base64,SHARED-ONLY"

            repository.saveSuperIslandHistory(singleImageHistory(id = 1, imageKey = "a", data = shared))
            // 同内容图片只有一行
            assertEquals(1, db.imageDao.countImages())

            // 第二条历史复用同一张图：仍只有一行
            repository.saveSuperIslandHistory(singleImageHistory(id = 2, imageKey = "b", data = shared))
            assertEquals(1, db.imageDao.countImages())

            // 删掉其中一条：另一条仍引用，图片保留
            repository.deleteSuperIslandHistoryById(1)
            assertEquals(1, db.imageDao.countImages())

            // 删掉最后一条：图片随之回收
            repository.deleteSuperIslandHistoryById(2)
            assertEquals(0, db.imageDao.countImages())
        }

    @Test
    fun truncationReclaimsOrphanedImages() =
        runBlocking {
            val db = SuperIslandHistoryTestDb()
            val repository = db.repository
            repository.saveSuperIslandHistory(singleImageHistory(id = 1, imageKey = "a", data = "data:image/png;base64,ONE"))
            repository.saveSuperIslandHistory(singleImageHistory(id = 2, imageKey = "b", data = "data:image/png;base64,TWO"))
            assertEquals(2, db.imageDao.countImages())

            // 只保留最新一条：被裁掉那条的图片回收
            repository.deleteOldSuperIslandHistory(keepCount = 1)
            assertEquals(1, db.imageDao.countImages())
        }

    /**
     * 组内条目与详情读取都必须把图片 id 解析为原文。
     *
     * 库中存的是图片 id；界面拿到 id 会显示成一串数字，因此两条读取路径都要反查。
     */
    @Test
    fun groupEntriesAndDetailResolveImageReferences() =
        runBlocking {
            val db = SuperIslandHistoryTestDb()
            val repository = db.repository
            val imageData = "data:image/png;base64,GROUP"
            repository.saveSuperIslandHistory(
                SuperIslandHistoryEntity(
                    id = 1,
                    content =
                        SuperIslandHistoryContent(
                            originalPackage = "com.miui.weather2",
                            mappedPackage = "com.miui.weather2",
                            featureId = "feature-1",
                        ),
                ).apply { picMap = mapOf("miui.focus.pic_cover" to imageData) },
            )

            // 库里存的是 id
            val raw = repository.getSuperIslandHistoryGroupPage("com.miui.weather2", limit = 10, offset = 0).single()
            assertTrue(raw.picMap.getValue("miui.focus.pic_cover").toLongOrNull() != null)

            // 组内条目解析为原文
            // 解析路径：与 SuperIslandHistoryStore.loadGroupEntries / loadEntryDetail 同一反查
            val lookup: suspend (Long) -> String? = { id -> db.imageDao.getImageDataById(id) }
            val resolvedGroup = SuperIslandHistoryStore.resolvePicMap(raw.picMap, lookup)
            assertEquals(imageData, resolvedGroup.getValue("miui.focus.pic_cover"))
            val detailRaw = repository.getSuperIslandHistoryById(1)
            assertNotNull(detailRaw)
            assertEquals(imageData, SuperIslandHistoryStore.resolvePicMap(detailRaw.picMap, lookup).getValue("miui.focus.pic_cover"))
        }

    /**
     * v16→v17：无主图片被回收，且迁移能在事务上下文内执行（`VACUUM` 需在事务之外）。
     *
     * 直接调用迁移函数而不是整库打开：Room 的版本校验会比对全部实体，本用例只关心回收与文件收缩。
     */
    @Test
    fun migrationReclaimsOrphanedImagesAndCompacts() {
        val driver = BundledSQLiteDriver()
        val connection: SQLiteConnection = driver.open(":memory:")
        connection.use { c ->
            c.execSQL(
                "CREATE TABLE super_island_history (" +
                    "id INTEGER NOT NULL PRIMARY KEY, sourceDeviceUuid TEXT, originalPackage TEXT, " +
                    "mappedPackage TEXT, appName TEXT, title TEXT, text TEXT, paramV2Raw TEXT, " +
                    "rawPayload TEXT, featureId TEXT, contentFingerprint TEXT)",
            )
            c.execSQL(
                "CREATE TABLE super_island_history_images (" +
                    "historyId INTEGER NOT NULL, imageKey TEXT NOT NULL, imageId INTEGER NOT NULL, " +
                    "PRIMARY KEY (historyId, imageKey))",
            )
            c.execSQL(
                "CREATE TABLE super_island_images (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, contentHash TEXT NOT NULL, " +
                    "data TEXT NOT NULL, lastUpdated INTEGER NOT NULL)",
            )
            c.execSQL("INSERT INTO super_island_history (id, originalPackage, title) VALUES (1, 'keep', 'kept')")
            c.execSQL("INSERT INTO super_island_images (id, contentHash, data, lastUpdated) VALUES (10, 'h10', 'DATA-KEPT', 1)")
            c.execSQL("INSERT INTO super_island_images (id, contentHash, data, lastUpdated) VALUES (11, 'h11', 'DATA-ORPHAN', 1)")
            c.execSQL("INSERT INTO super_island_history_images (historyId, imageKey, imageId) VALUES (1, 'a', 10)")

            val migration = AppDatabaseMigrations.ALL.first { it.startVersion == 16 && it.endVersion == 17 }
            migration.migrate(c)

            // 被引用的留下，无主的消失
            assertEquals(1L, c.scalarLong("SELECT COUNT(*) FROM super_island_images"))
            assertEquals(10L, c.scalarLong("SELECT id FROM super_island_images"))
            // 引用与历史原样保留
            assertEquals(1L, c.scalarLong("SELECT COUNT(*) FROM super_island_history_images"))
            assertEquals(1L, c.scalarLong("SELECT COUNT(*) FROM super_island_history"))
        }
    }

    /**
     * 分组头部条目也必须携带解析后的图片原文。
     *
     * 界面用头部条目画分组图标：拿到未解析的图片 id 时只能回落到按包名取图标，
     * 表现为「展开分组后才出现岛内图标」。
     */
    @Test
    fun groupHeaderEntriesCarryResolvedIconData() =
        runBlocking {
            val db = SuperIslandHistoryTestDb()
            val repository = db.repository
            val icon = "data:image/png;base64,APP-ICON"
            repository.saveSuperIslandHistory(
                SuperIslandHistoryEntity(
                    id = 1,
                    content =
                        SuperIslandHistoryContent(
                            originalPackage = "com.android.incallui",
                            mappedPackage = "com.android.incallui",
                            featureId = "f1",
                            title = "通话",
                        ),
                ).apply { picMap = mapOf("miui.focus.pic_app_icon" to icon) },
            )

            // 分页源的头部取自 getSuperIslandHistoryPreviews
            val headers = repository.getSuperIslandHistoryPreviews(perGroupLimit = 3)
            val resolved =
                SuperIslandHistoryStore.resolvePicMap(
                    headers.single().entity.picMap,
                ) { id -> db.imageDao.getImageDataById(id) }

            assertEquals(icon, resolved.getValue("miui.focus.pic_app_icon"))
        }

    /**
     * 经 append 写入的条目必须保留图片引用。
     *
     * append 会先算事件指纹再写库；指纹列不在构造参数里，
     * copy 之后必须把不落库的 picMap 重新挂回，否则写入的图片映射为空。
     */
    @Test
    fun appendKeepsImageBindings() =
        runBlocking {
            val assembly = DatabaseRepository(newInMemoryDatabase())
            DatabaseRepository.initialize(assembly)
            val repository = assembly.superIslandHistoryRepository
            val imageDao = assembly.superIslandImageDao
            val icon = "data:image/png;base64,APPENDING"
            val done = CompletableFuture<Void>()

            SuperIslandHistoryStore.append(
                SuperIslandHistoryEntry(
                    id = 1,
                    content =
                        SuperIslandHistoryContent(
                            originalPackage = "com.example",
                            mappedPackage = "com.example",
                            featureId = "f-append",
                            title = "append",
                        ),
                    picMap = mapOf("miui.focus.pic_app_icon" to icon),
                ),
            ) { done.complete(null) }
            done.get(10, TimeUnit.SECONDS)

            // 详情读取与分组头部两条路径都必须能反查回图片原文
            val detail = repository.getSuperIslandHistoryById(1)
            assertNotNull(detail)
            val detailResolved = SuperIslandHistoryStore.resolvePicMap(detail.picMap) { id -> imageDao.getImageDataById(id) }
            assertEquals(icon, detailResolved.getValue("miui.focus.pic_app_icon"))

            val headerPicMap =
                repository
                    .getSuperIslandHistoryPreviews(perGroupLimit = 3)
                    .single()
                    .entity.picMap
            val headerResolved = SuperIslandHistoryStore.resolvePicMap(headerPicMap) { id -> imageDao.getImageDataById(id) }
            assertEquals(icon, headerResolved.getValue("miui.focus.pic_app_icon"))
        }

    /** 构造一条只带一张图片的历史。 */
    private fun singleImageHistory(
        id: Long,
        imageKey: String,
        data: String,
    ): SuperIslandHistoryEntity =
        SuperIslandHistoryEntity(
            id = id,
            content =
                SuperIslandHistoryContent(
                    originalPackage = "com.miui.weather2",
                    mappedPackage = "com.miui.weather2",
                    featureId = "feature-$id",
                    title = "title-$id",
                ),
        ).apply { picMap = mapOf(imageKey to data) }

    /** 构造一条最小可用的历史条目。 */
    private fun historyEntry(
        id: Long,
        picMap: Map<String, String>,
    ): SuperIslandHistoryEntity =
        SuperIslandHistoryEntity(
            id = id,
            content =
                SuperIslandHistoryContent(
                    originalPackage = "com.example",
                    featureId = "feature-$id",
                ),
        ).apply { this.picMap = picMap }

    /** 取首行首列的整数。 */
    private fun SQLiteConnection.scalarLong(sql: String): Long =
        prepare(sql).use {
            it.step()
            it.getLong(0)
        }

    /** 取首行首列的文本。 */
    private fun SQLiteConnection.scalarString(sql: String): String =
        prepare(sql).use {
            it.step()
            it.getText(0)
        }

    /** 列出某张表的列名。 */
    private fun columnNames(connection: SQLiteConnection): List<String> =
        connection.prepare("PRAGMA table_info(super_island_history)").use { statement ->
            val names = mutableListOf<String>()
            while (statement.step()) names.add(statement.getText(1))
            names
        }
}
