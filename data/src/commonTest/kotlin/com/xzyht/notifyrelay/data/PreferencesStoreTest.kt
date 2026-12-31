package com.xzyht.notifyrelay.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.xzyht.notifyrelay.data.database.entity.AppConfigEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** PreferencesStore 的键值语义与旧表迁移。 */
class PreferencesStoreTest {
    private class FakeDataStore : DataStore<Preferences> {
        private val state = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> get() = state

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            val updated = transform(state.value)
            state.value = updated
            return updated
        }
    }

    @Test
    fun dataStoreReadWriteRoundTrip() =
        runBlocking {
            val store = DataStorePreferencesStore(FakeDataStore())
            assertNull(store.getString("general_a"))
            store.putString("general_a", "1")
            assertEquals("1", store.getString("general_a"))
            store.putString("general_a", "")
            assertEquals("", store.getString("general_a"))
            store.putString("general_b", "true")
            assertEquals("true", store.getString("general_b"))
        }

    @Test
    fun migrationCopiesLegacyRowsAndKeepsExistingValues() =
        runBlocking {
            val fake = FakeDataStore()
            val store = DataStorePreferencesStore(fake)
            store.putString("general_existing", "new")
            store.migrateFrom(listOf(AppConfigEntity("general_old", "old"), AppConfigEntity("general_existing", "old")))
            assertEquals("old", store.getString("general_old"))
            assertEquals("new", store.getString("general_existing"))
        }

    @Test
    fun dataStoreStoreWorksThroughStorageCore() =
        runBlocking {
            val store = DataStorePreferencesStore(FakeDataStore())
            val core = StorageCore(store)
            core.putBoolean("flag", true, Storage.PrefsType.FILTER)
            assertEquals(true, core.getBoolean("flag", false, Storage.PrefsType.FILTER))
            assertEquals(false, core.getBoolean("flag", false, Storage.PrefsType.GENERAL))
            core.putStringSet("tags", linkedSetOf("a", "b"), Storage.PrefsType.DEVICE)
            assertEquals(setOf("a", "b"), core.getStringSet("tags", emptySet(), Storage.PrefsType.DEVICE))
            core.remove("flag", Storage.PrefsType.FILTER)
            assertEquals(false, core.getBoolean("flag", true, Storage.PrefsType.FILTER))
        }
}
