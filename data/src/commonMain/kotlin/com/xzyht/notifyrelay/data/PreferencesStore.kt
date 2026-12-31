package com.xzyht.notifyrelay.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.xzyht.notifyrelay.data.database.dao.AppConfigDao
import com.xzyht.notifyrelay.data.database.entity.AppConfigEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import okio.Path.Companion.toPath

/** 偏好键值的最底层读写抽象：键已带命名空间前缀，值统一为字符串。 */
interface PreferencesStore {
    suspend fun getString(key: String): String?

    suspend fun putString(
        key: String,
        value: String,
    )

    suspend fun remove(key: String)
}

/** 旧存储后端：经 Room 的 app_config 表读写。 */
class RoomPreferencesStore(
    private val appConfigDao: AppConfigDao,
) : PreferencesStore {
    override suspend fun getString(key: String): String? = appConfigDao.getValue(key)

    override suspend fun putString(
        key: String,
        value: String,
    ) {
        appConfigDao.insert(AppConfigEntity(key, value))
    }

    override suspend fun remove(key: String) {
        appConfigDao.insert(AppConfigEntity(key, ""))
    }
}

/** Preferences DataStore 后端：所有值以字符串存储，保持与旧表一致的键名与取值。 */
class DataStorePreferencesStore(
    private val dataStore: DataStore<Preferences>,
) : PreferencesStore {
    override suspend fun getString(key: String): String? = dataStore.data.first()[stringPreferencesKey(key)]

    override suspend fun putString(
        key: String,
        value: String,
    ) {
        dataStore.edit { preferences -> preferences[stringPreferencesKey(key)] = value }
    }

    override suspend fun remove(key: String) {
        dataStore.edit { preferences -> preferences[stringPreferencesKey(key)] = "" }
    }

    /** 把旧 app_config 表中的键值一次性复制进 DataStore；已存在的键保留 DataStore 中的当前值。 */
    suspend fun migrateFrom(legacy: List<AppConfigEntity>) {
        if (legacy.isEmpty()) return
        dataStore.edit { preferences ->
            for (entry in legacy) {
                val preferenceKey = stringPreferencesKey(entry.key)
                if (!preferences.contains(preferenceKey)) {
                    preferences[preferenceKey] = entry.value
                }
            }
        }
    }
}

/** 创建平台侧文件型 Preferences DataStore。 */
fun createPreferencesDataStore(path: String): DataStore<Preferences> =
    PreferenceDataStoreFactory.createWithPath(
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    ) {
        path.toPath()
    }
