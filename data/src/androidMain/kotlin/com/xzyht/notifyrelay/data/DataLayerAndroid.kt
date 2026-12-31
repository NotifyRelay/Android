package com.xzyht.notifyrelay.data

import android.content.Context
import com.xzyht.notifyrelay.data.database.AppDatabaseFactory
import com.xzyht.notifyrelay.data.database.repository.DatabaseRepository
import com.xzyht.notifyrelay.data.platform.AndroidLegacyStoragePort
import com.xzyht.notifyrelay.data.platform.LegacyStoragePortRegistry

/**
 * Android 侧数据层初始化入口：用应用 Context 创建 Room 数据库并注入公共端的存储与仓储单例。
 *
 * 应用启动时调用 [initialize]；旧调用点（仅持有 Context）可调用 [ensureInitialized] 按需初始化。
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
            LegacyStoragePortRegistry.install(AndroidLegacyStoragePort(context.applicationContext))
            val repository = createRepository(context)
            val dataStorePath = java.io.File(context.applicationContext.filesDir, "preferences_store.preferences_pb").absolutePath
            Storage.initialize(repository, dataStorePath)
            initialized = true
        }
    }

    /** 供仅持有 Context 的旧调用点按需初始化。 */
    fun ensureInitialized(context: Context) {
        if (!Storage.isInitialized()) initialize(context)
    }
}
