package com.xzyht.notifyrelay.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** 类型化 AppPreferences 与旧值迁移。 */
class AppPreferencesTest {
    private class FakeDataStore(
        initial: Preferences = emptyPreferences(),
    ) : DataStore<Preferences> {
        private val state = MutableStateFlow(initial)
        override val data: Flow<Preferences> get() = state

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            val updated = transform(state.value)
            state.value = updated
            return updated
        }
    }

    @BeforeTest
    fun reset() =
        runBlocking {
            // 每次使用独立实例：通过反射重置单例仅用于测试环境
            resetAppPreferencesForTest()
        }

    @AfterTest
    fun tearDown() =
        runBlocking {
            resetAppPreferencesForTest()
        }

    @Test
    fun typedRoundTrip() =
        runBlocking {
            AppPreferences.initializeWith(FakeDataStore())
            AppPreferences.put(prefBoolean("flag"), true)
            AppPreferences.put(prefInt("count"), 42)
            AppPreferences.put(prefLong("big"), 123456789L)
            AppPreferences.put(prefFloat("ratio"), 0.75f)
            AppPreferences.put(prefString("name"), "hello")
            AppPreferences.put(prefStringSet("tags"), setOf("a", "b"))
            assertEquals(true, AppPreferences.get(prefBoolean("flag"), false))
            assertEquals(42, AppPreferences.get(prefInt("count"), 0))
            assertEquals(123456789L, AppPreferences.get(prefLong("big"), 0L))
            assertEquals(0.75f, AppPreferences.get(prefFloat("ratio"), 0f))
            assertEquals("hello", AppPreferences.get(prefString("name"), ""))
            assertEquals(setOf("a", "b"), AppPreferences.get(prefStringSet("tags"), emptySet()))
        }

    @Test
    fun namespaceIsolation() =
        runBlocking {
            AppPreferences.initializeWith(FakeDataStore())
            AppPreferences.put(prefBoolean("flag", PrefNamespace.FILTER), true)
            assertEquals(true, AppPreferences.get(prefBoolean("flag", PrefNamespace.FILTER), false))
            assertEquals(false, AppPreferences.get(prefBoolean("flag", PrefNamespace.GENERAL), false))
        }

    @Test
    fun removeFallsBackToDefault() =
        runBlocking {
            AppPreferences.initializeWith(FakeDataStore())
            AppPreferences.put(prefBoolean("flag"), true)
            AppPreferences.remove(prefBoolean("flag"))
            assertFalse(AppPreferences.get(prefBoolean("flag"), false))
            assertNull(AppPreferences.snapshot.value[booleanPreferencesKey("general_flag")])
        }

    @Test
    fun migratesLegacyStringValuesAndAppConfig() =
        runBlocking {
            val migration = PreferenceMigration(emptyMap())
            val current =
                emptyPreferences()
                    .toMutablePreferences()
                    .apply {
                        this[stringPreferencesKey("general_isFirstLaunch")] = "false"
                        this[stringPreferencesKey("filter_enable_dedup")] = "true"
                        this[stringPreferencesKey("general_agreedManifestPermissions")] = "[\"a\",\"b\"]"
                        this[stringPreferencesKey("general_prefs_schema_version")] = "0"
                    }.toPreferences()
            val migrated = migration.migrate(current)
            assertEquals(false, migrated[booleanPreferencesKey("general_isFirstLaunch")])
            assertEquals(true, migrated[booleanPreferencesKey("filter_enable_dedup")])
            assertEquals(setOf("a", "b"), migrated[stringSetPreferencesKey("general_agreedManifestPermissions")])
            assertEquals(null, migrated[stringPreferencesKey("general_isFirstLaunch")] as? String)
            assertEquals(1, migrated[intPreferencesKey("general_prefs_schema_version")])
        }

    @Test
    fun migrationDropsInvalidValues() =
        runBlocking {
            val migration = PreferenceMigration(emptyMap())
            val current =
                emptyPreferences()
                    .toMutablePreferences()
                    .apply {
                        this[stringPreferencesKey("general_isFirstLaunch")] = "not-a-bool"
                        this[stringPreferencesKey("filter_enable_dedup")] = "true"
                        this[stringPreferencesKey("general_prefs_schema_version")] = "0"
                    }.toPreferences()
            val migrated = migration.migrate(current)
            assertEquals(null, migrated[stringPreferencesKey("general_isFirstLaunch")] as? String)
            assertEquals(null, migrated[booleanPreferencesKey("general_isFirstLaunch")])
            assertEquals(true, migrated[booleanPreferencesKey("filter_enable_dedup")])
        }
}
