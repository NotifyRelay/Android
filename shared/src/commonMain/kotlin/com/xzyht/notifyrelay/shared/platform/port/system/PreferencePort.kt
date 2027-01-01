package com.xzyht.notifyrelay.shared.platform.port.system

import androidx.compose.runtime.staticCompositionLocalOf

/** 键值偏好设置端口：读走进程内快照，写走挂起调用。 */
interface PreferencePort {
    fun getBoolean(
        key: String,
        default: Boolean = false,
    ): Boolean

    suspend fun putBoolean(
        key: String,
        value: Boolean,
    )

    fun getInt(
        key: String,
        default: Int = 0,
    ): Int

    suspend fun putInt(
        key: String,
        value: Int,
    )

    fun getString(
        key: String,
        default: String = "",
    ): String

    suspend fun putString(
        key: String,
        value: String,
    )
}

/** 以公共类型化偏好存储实现宿主偏好端口，两端共用。 */
object AppPreferencesPort : PreferencePort {
    override fun getBoolean(
        key: String,
        default: Boolean,
    ): Boolean =
        com.xzyht.notifyrelay.data.AppPreferences
            .get(
                com.xzyht.notifyrelay.data
                    .prefBoolean(key),
                default,
            )

    override suspend fun putBoolean(
        key: String,
        value: Boolean,
    ) {
        com.xzyht.notifyrelay.data.AppPreferences
            .put(
                com.xzyht.notifyrelay.data
                    .prefBoolean(key),
                value,
            )
    }

    override fun getInt(
        key: String,
        default: Int,
    ): Int =
        com.xzyht.notifyrelay.data.AppPreferences
            .get(
                com.xzyht.notifyrelay.data
                    .prefInt(key),
                default,
            )

    override suspend fun putInt(
        key: String,
        value: Int,
    ) {
        com.xzyht.notifyrelay.data.AppPreferences
            .put(
                com.xzyht.notifyrelay.data
                    .prefInt(key),
                value,
            )
    }

    override fun getString(
        key: String,
        default: String,
    ): String =
        com.xzyht.notifyrelay.data.AppPreferences
            .get(
                com.xzyht.notifyrelay.data
                    .prefString(key),
                default,
            )

    override suspend fun putString(
        key: String,
        value: String,
    ) {
        com.xzyht.notifyrelay.data.AppPreferences
            .put(
                com.xzyht.notifyrelay.data
                    .prefString(key),
                value,
            )
    }
}

/** 由宿主提供实现。 */
val LocalPreferencePort = staticCompositionLocalOf<PreferencePort?> { null }
