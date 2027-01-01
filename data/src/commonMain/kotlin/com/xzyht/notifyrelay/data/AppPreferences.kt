package com.xzyht.notifyrelay.data

import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.xzyht.notifyrelay.base.log.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import okio.Path.Companion.toPath
import java.io.File

/** 偏好命名空间：各命名空间沿用历史键名前缀，已发布键名不可更改。 */
enum class PrefNamespace(
    val prefix: String,
) {
    GENERAL("general_"),
    DEVICE("device_"),
    FILTER("filter_"),
    SCRCPY("scrcpy_"),
}

/** 布尔偏好键。 */
fun prefBoolean(
    name: String,
    namespace: PrefNamespace = PrefNamespace.GENERAL,
): Preferences.Key<Boolean> = booleanPreferencesKey(namespace.prefix + name)

/** 整数偏好键。 */
fun prefInt(
    name: String,
    namespace: PrefNamespace = PrefNamespace.GENERAL,
): Preferences.Key<Int> = intPreferencesKey(namespace.prefix + name)

/** 长整数偏好键。 */
fun prefLong(
    name: String,
    namespace: PrefNamespace = PrefNamespace.GENERAL,
): Preferences.Key<Long> = longPreferencesKey(namespace.prefix + name)

/** 浮点数偏好键。 */
fun prefFloat(
    name: String,
    namespace: PrefNamespace = PrefNamespace.GENERAL,
): Preferences.Key<Float> = floatPreferencesKey(namespace.prefix + name)

/** 字符串偏好键。 */
fun prefString(
    name: String,
    namespace: PrefNamespace = PrefNamespace.GENERAL,
): Preferences.Key<String> = stringPreferencesKey(namespace.prefix + name)

/** 字符串集合偏好键。 */
fun prefStringSet(
    name: String,
    namespace: PrefNamespace = PrefNamespace.GENERAL,
): Preferences.Key<Set<String>> = stringSetPreferencesKey(namespace.prefix + name)

/** 偏好值的目标类型。 */
internal enum class PrefKind {
    BOOLEAN,
    INT,
    LONG,
    FLOAT,
    STRING,
    STRING_SET,
}

/**
 * 全部持久化键的类型注册表。
 *
 * 旧版把所有值以字符串写入 DataStore 与 Room 的 app_config 表；迁移时按键名查出目标类型后转换。
 * 新增键必须在此登记目标类型。
 */
internal object PreferenceSchema {
    private val booleanNames =
        setOf(
            "general_miplay_receiver_enabled",
            "general_super_island_image_db_migrated",
            "general_isFirstLaunch",
            "general_udp_discovery_enabled",
            "general_developer_mode_enabled",
            "general_clipboard_sync_enabled",
            "general_remote_media_island_enabled",
            "general_superisland_send_to_other_devices",
            "general_superisland_enabled",
            "general_super_island_floating_window",
            "general_super_island_notification_list",
            "general_super_island_mirror_filter_enabled",
            "general_superisland_show",
            "general_superisland_copy_image_data",
            "general_debug_ui_enabled",
            "general_filtered_notification_log_enabled",
            "general_overlay_region_debug",
            "general_chat_test_enabled",
            "general_glass_render_enabled",
            "general_glass_progressive_blur",
            "general_capsule_lyrics_enabled",
            "general_send_media_notifications_enabled",
            "general_desktop_overlay_enabled",
            "general_desktop_overlay_spectrum_enabled",
            "general_desktop_overlay_media_controls_enabled",
            "general_desktop_overlay_balance_enabled",
            "general_desktop_overlay_battery_enabled",
            "general_desktop_overlay_battery_hide_disconnected",
            "general_desktop_overlay_keyboard_enabled",
            "general_desktop_overlay_clock_enabled",
            "general_desktop_overlay_clock_show_seconds",
            "general_desktop_overlay_clock_use_24_hour",
            "general_desktop_window_maximized",
            "general_check_update_include_prerelease",
            "general_migration_completed",
            "filter_enable_package_group_mapping",
            "filter_enable_dedup",
            "filter_enable_peer",
            "filter_enable_lock_screen_only",
            "scrcpy_camera_high_speed",
            "scrcpy_audio_enabled",
            "scrcpy_audio_dup",
            "scrcpy_no_audio_playback",
            "scrcpy_require_audio",
            "scrcpy_forward_microphone",
            "scrcpy_turn_screen_off",
            "scrcpy_no_control",
            "scrcpy_no_video",
            "scrcpy_physical_keyboard",
            "scrcpy_virtual_display_enabled",
            "scrcpy_low_latency",
            "scrcpy_adb_pairing_auto_discover_on_dialog_open",
            "scrcpy_adb_auto_reconnect_paired_device",
            "scrcpy_adb_mdns_lan_discovery",
            "scrcpy_fullscreen_debug_info",
            "scrcpy_show_fullscreen_virtual_buttons",
            "scrcpy_keep_screen_on_when_streaming",
        )

    private val intNames =
        setOf(
            "general_notification_dump_long_press_action",
            "general_lyrics_split_mode",
            "general_remote_media_message_receive_mode",
            "general_desktop_overlay_media_auto_collapse_ms",
            "general_desktop_overlay_balance_interval_ms",
            "general_theme_base_index",
            "general_glass_blur_radius",
            "general_glass_surface_alpha",
            "general_audio_relay_mode",
            "general_spec_injection_mode",
            "general_log_level",
            "general_prefs_schema_version",
            "scrcpy_display_orientation",
        )

    private val longNames = setOf("general_remote_media_auto_collapse_ms", "general_overlay_landscape_scale")

    private val floatNames =
        setOf(
            "general_desktop_overlay_balance_scale",
            "general_desktop_overlay_balance_outline_width",
            "general_desktop_overlay_keyboard_scale",
            "general_desktop_overlay_keyboard_outline_width",
            "general_desktop_overlay_clock_scale",
            "general_desktop_overlay_clock_outline_width",
        )

    private val stringSetNames = setOf("general_agreedManifestPermissions")

    /** 查询键的目标类型；未登记的旧键返回 null（迁移按未知键处理）。 */
    fun kindOf(name: String): PrefKind? =
        when {
            name in booleanNames -> PrefKind.BOOLEAN
            name in intNames -> PrefKind.INT
            name in longNames -> PrefKind.LONG
            name in floatNames -> PrefKind.FLOAT
            name in stringSetNames -> PrefKind.STRING_SET
            name.startsWith("general_pinned_apps_") -> PrefKind.STRING_SET
            name.startsWith("scrcpy_settings_") -> PrefKind.STRING
            // 其余已知的字符串键由默认分支承接：非保留前缀且不是已知旧名单键时按字符串保留
            name.startsWith("general_") || name.startsWith("filter_") || name.startsWith("scrcpy_") || name.startsWith("device_") -> PrefKind.STRING
            else -> null
        }

    /** 该类型是否已在偏好集合中存在同名键。 */
    fun contains(
        preferences: Preferences,
        name: String,
        kind: PrefKind,
    ): Boolean =
        when (kind) {
            PrefKind.BOOLEAN -> preferences.contains(booleanPreferencesKey(name))
            PrefKind.INT -> preferences.contains(intPreferencesKey(name))
            PrefKind.LONG -> preferences.contains(longPreferencesKey(name))
            PrefKind.FLOAT -> preferences.contains(floatPreferencesKey(name))
            PrefKind.STRING -> preferences.contains(stringPreferencesKey(name))
            PrefKind.STRING_SET -> preferences.contains(stringSetPreferencesKey(name))
        }
}

/**
 * 旧偏好值到类型化偏好的迁移。
 *
 * 输入包含两类旧数据：现有 DataStore 中按字符串保存的全部键值，以及打开数据库前从旧 app_config 表捕获的行。
 * 转换非法、空串或已由旧 remove 写入空串的键被移除并记录告警，之后读取回落默认值；迁移幂等。
 */
internal class PreferenceMigration(
    private val legacyAppConfig: Map<String, String>,
) : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences): Boolean = (currentData[intPreferencesKey(SCHEMA_VERSION_KEY)] ?: 0) < SCHEMA_VERSION

    override suspend fun migrate(currentData: Preferences): Preferences {
        val mutable = currentData.toMutablePreferences()
        // 1. 现有 DataStore 中的旧字符串值
        for ((key, value) in currentData.asMap()) {
            val name = key.name
            if (name == SCHEMA_VERSION_KEY) {
                mutable.remove(stringPreferencesKey(name))
                continue
            }
            val kind = PreferenceSchema.kindOf(name) ?: continue
            val raw = value as? String ?: continue
            mutable.remove(stringPreferencesKey(name))
            val converted = parse(kind, raw)
            if (converted == null) {
                Logger.w(TAG, "偏好迁移丢弃非法旧值 key=" + name)
            } else {
                putTyped(mutable, name, kind, converted)
            }
        }
        // 2. 旧 app_config 表行：仅在目标类型键尚不存在时补齐
        for ((name, raw) in legacyAppConfig) {
            if (name == SCHEMA_VERSION_KEY) continue
            val kind =
                PreferenceSchema.kindOf(name) ?: run {
                    Logger.w(TAG, "偏好迁移忽略未知旧键 key=" + name)
                    null
                } ?: continue
            if (PreferenceSchema.contains(mutable, name, kind)) continue
            val converted = parse(kind, raw)
            if (converted == null) {
                Logger.w(TAG, "偏好迁移丢弃非法 app_config 值 key=" + name)
            } else {
                putTyped(mutable, name, kind, converted)
            }
        }
        mutable[intPreferencesKey(SCHEMA_VERSION_KEY)] = SCHEMA_VERSION
        return mutable
    }

    override suspend fun cleanUp() = Unit

    private fun parse(
        kind: PrefKind,
        raw: String,
    ): Any? =
        when (kind) {
            PrefKind.BOOLEAN ->
                raw
                    .trim()
                    .lowercase()
                    .takeIf { it == "true" || it == "false" }
                    ?.toBoolean()
            PrefKind.INT -> raw.trim().toIntOrNull()
            PrefKind.LONG -> raw.trim().toLongOrNull()
            PrefKind.FLOAT -> raw.trim().toFloatOrNull()
            PrefKind.STRING -> raw.takeIf { it.isNotEmpty() }
            PrefKind.STRING_SET -> parseStringSet(raw)
        }

    private fun parseStringSet(raw: String): Set<String>? {
        val text = raw.trim()
        if (text.isEmpty() || text == "null") return null
        return try {
            legacyJson.decodeFromString(LIST_SERIALIZER, text).toSet()
        } catch (_: Exception) {
            null
        }
    }

    private fun putTyped(
        target: MutablePreferences,
        name: String,
        kind: PrefKind,
        value: Any,
    ) {
        when (kind) {
            PrefKind.BOOLEAN -> target[booleanPreferencesKey(name)] = value as Boolean
            PrefKind.INT -> target[intPreferencesKey(name)] = value as Int
            PrefKind.LONG -> target[longPreferencesKey(name)] = value as Long
            PrefKind.FLOAT -> target[floatPreferencesKey(name)] = value as Float
            PrefKind.STRING -> target[stringPreferencesKey(name)] = value as String
            PrefKind.STRING_SET ->
                @Suppress("UNCHECKED_CAST")
                target[stringSetPreferencesKey(name)] = value as Set<String>
        }
    }

    private companion object {
        const val TAG = "AppPreferences"
        const val SCHEMA_VERSION = 1
        const val SCHEMA_VERSION_KEY = "general_prefs_schema_version"
        val legacyJson =
            Json {
                ignoreUnknownKeys = true
                isLenient = true
            }
        val LIST_SERIALIZER = ListSerializer(String.serializer())
    }
}

/**
 * 打开数据库前从旧 Room 的 app_config 表只读捕获键值。
 *
 * 数据库文件不存在、表不存在或读取失败时返回空映射。
 */
object LegacyAppConfigReader {
    private const val TAG = "AppPreferences"

    fun read(dbPath: String): Map<String, String> {
        val file = File(dbPath)
        if (!file.isFile) return emptyMap()
        return try {
            BundledSQLiteDriver().open(dbPath).use { connection -> readAll(connection) }
        } catch (e: Exception) {
            Logger.w(TAG, "读取旧 app_config 表失败，跳过旧表补齐", e)
            emptyMap()
        }
    }

    private fun readAll(connection: SQLiteConnection): Map<String, String> {
        val hasTable =
            connection.prepare("SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'app_config'").use { statement ->
                statement.step()
            }
        if (!hasTable) return emptyMap()
        val result = linkedMapOf<String, String>()
        connection.prepare("SELECT `key`, value FROM app_config").use { statement ->
            while (statement.step()) {
                if (!statement.isNull(0)) {
                    result[statement.getText(0)] = if (statement.isNull(1)) "" else statement.getText(1)
                }
            }
        }
        return result
    }
}

/**
 * 类型化偏好存储。
 *
 * 持有唯一 Preferences DataStore 实例；读走进程内快照（由平台启动时完成首次迁移后装载），
 * 写经 DataStore.edit 落到磁盘并同步更新快照。键由 prefBoolean/prefInt/prefLong/prefFloat/prefString/prefStringSet 构造。
 */
object AppPreferences {
    private const val TAG = "AppPreferences"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()

    private var dataStore: DataStore<Preferences>? = null

    private val _snapshot = MutableStateFlow<Preferences>(emptyPreferences())

    /** 当前偏好快照，供观察；读写均不访问磁盘。 */
    val snapshot: MutableStateFlow<Preferences> = _snapshot

    @Volatile
    private var initialized = false

    /** 是否已初始化。 */
    fun isInitialized(): Boolean = initialized

    /**
     * 创建文件型 DataStore 并完成首次迁移与快照装载；重复调用无副作用。
     *
     * @param path DataStore 文件路径
     * @param legacyAppConfig 打开数据库前从旧 app_config 表捕获的键值
     */
    suspend fun initialize(
        path: String,
        legacyAppConfig: Map<String, String> = emptyMap(),
    ) {
        if (initialized) return
        val store =
            PreferenceDataStoreFactory.createWithPath(
                migrations = listOf(PreferenceMigration(legacyAppConfig)),
                scope = scope,
            ) {
                path.toPath()
            }
        initializeWith(store)
    }

    /** 使用给定 DataStore 初始化（测试与平台共用）。 */
    internal suspend fun initializeWith(store: DataStore<Preferences>) {
        if (initialized) return
        dataStore = store
        _snapshot.value = store.data.first()
        initialized = true
    }

    /** 读取类型化偏好值；未初始化或键缺失时返回 [default]。 */
    @Suppress("UNCHECKED_CAST")
    fun <T> get(
        key: Preferences.Key<T>,
        default: T,
    ): T {
        val value = _snapshot.value[key] as? T ?: return default
        return value
    }

    /** 判断键是否已存在。 */
    fun <T> contains(key: Preferences.Key<T>): Boolean = _snapshot.value.contains(key)

    /** 观察某个键的值变化；缺失时返回 [default]。 */
    fun <T> observe(
        key: Preferences.Key<T>,
        default: T,
    ): Flow<T> = _snapshot.map { it[key] ?: default }.distinctUntilChanged()

    /** 写入偏好值并等待落盘完成。 */
    suspend fun <T> put(
        key: Preferences.Key<T>,
        value: T,
    ) {
        val store = dataStore ?: return
        _snapshot.value = _snapshot.value.toMutablePreferences().apply { this[key] = value }
        writeMutex.withLock {
            val result = store.edit { preferences -> preferences[key] = value }
            _snapshot.value = result
        }
    }

    /** 写入偏好值；快照立即反映新值，落盘在后台按序执行。 */
    fun <T> set(
        key: Preferences.Key<T>,
        value: T,
    ) {
        if (dataStore == null) return
        _snapshot.value = _snapshot.value.toMutablePreferences().apply { this[key] = value }
        val store = dataStore ?: return
        scope.launch {
            writeMutex.withLock {
                runCatching { store.edit { preferences -> preferences[key] = value } }
                    .onFailure { Logger.w(TAG, "写入偏好失败 key=" + key.name, it) }
            }
        }
    }

    /** 删除键并等待完成；之后读取返回默认值。 */
    suspend fun <T> remove(key: Preferences.Key<T>) {
        val store = dataStore ?: return
        _snapshot.value = _snapshot.value.toMutablePreferences().apply { remove(key) }
        writeMutex.withLock {
            val result = store.edit { preferences -> preferences.remove(key) }
            _snapshot.value = result
        }
    }

    /** 删除键；快照立即移除，落盘在后台按序执行。 */
    fun <T> removeAsync(key: Preferences.Key<T>) {
        val store = dataStore ?: return
        _snapshot.value = _snapshot.value.toMutablePreferences().apply { remove(key) }
        scope.launch {
            writeMutex.withLock {
                runCatching { store.edit { preferences -> preferences.remove(key) } }
                    .onFailure { Logger.w(TAG, "删除偏好失败 key=" + key.name, it) }
            }
        }
    }

    /** 测试用：清空实例状态。 */
    internal fun resetForTest() {
        dataStore = null
        initialized = false
        _snapshot.value = emptyPreferences()
    }
}

/** 测试用：重置单例状态。 */
internal fun resetAppPreferencesForTest() {
    AppPreferences.resetForTest()
}
