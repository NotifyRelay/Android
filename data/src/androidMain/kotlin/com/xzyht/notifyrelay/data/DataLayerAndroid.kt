package com.xzyht.notifyrelay.data

import android.content.Context
import com.xzyht.notifyrelay.data.database.AppDatabaseBuilder
import com.xzyht.notifyrelay.data.database.AppDatabaseFactory
import com.xzyht.notifyrelay.data.database.repository.DatabaseRepository
import com.xzyht.notifyrelay.data.platform.AndroidLegacyStoragePort
import com.xzyht.notifyrelay.data.platform.LegacyStoragePortRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.io.File

/**
 * Android 侧数据层初始化入口：先完成类型化 Preferences 迁移，再用应用 Context 打开 Room 数据库并注入单例。
 *
 * 初始化顺序：
 * 1. 从已存在的 Room 数据库只读捕获旧 app_config 键值；
 * 2. 装载类型化 Preferences DataStore（旧字符串值按注册表转换）；
 * 3. 打开 Room：执行 v17→v18 迁移删除 app_config 表并为通知记录补 groupPackage 列。
 */
object DataLayerAndroid {
    @Volatile
    private var initialized = false

    /** 创建/获取数据库仓库实例（不改变全局初始化状态）。 */
    fun createRepository(context: Context): DatabaseRepository {
        val database = AppDatabaseFactory.getDatabase(context.applicationContext)
        return DatabaseRepository(database)
    }

    /**
     * 初始化公共端存储与仓储单例；重复调用无副作用。
     *
     * [LegacyStoragePortRegistry] 必须在 [createRepository] 之前注入：数据库首次创建时
     * 的回调会启动旧存储迁移，迁移经该端口读取旧 JSON 文件与已安装应用。
     */
    fun initialize(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val appContext = context.applicationContext
            LegacyStoragePortRegistry.install(AndroidLegacyStoragePort(appContext))
            val dataStorePath = File(appContext.filesDir, "preferences_store.preferences_pb").absolutePath
            val dbPath = File(appContext.getDatabasePath(AppDatabaseBuilder.DATABASE_NAME).absolutePath).absolutePath
            val legacyConfig = LegacyAppConfigReader.read(dbPath)
            runBlocking(Dispatchers.IO) {
                AppPreferences.initialize(dataStorePath, legacyConfig)
            }
            val repository = createRepository(appContext)
            DatabaseRepository.initialize(repository)
            initialized = true
        }
    }

    /** 供仅持有 Context 的旧调用点按需初始化。 */
    fun ensureInitialized(context: Context) {
        if (!AppPreferences.isInitialized()) initialize(context)
    }
}
