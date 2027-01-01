package com.xzyht.notifyrelay.data.config

import com.xzyht.notifyrelay.base.util.json.appConfigJson
import com.xzyht.notifyrelay.data.AppPreferences
import com.xzyht.notifyrelay.data.PrefNamespace
import com.xzyht.notifyrelay.data.prefString
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpySettings

/**
 * scrcpy 配置读写。
 *
 * 存储格式为单份 JSON 文档：`scrcpy_settings`（全局字段）与 `scrcpy_settings_<deviceUuid>`（按设备字段）。
 * 文档缺失或解析失败时回落到默认值；未知字段被忽略，因此新增字段不需要迁移旧数据。
 *
 * 旧版本逐键写入的 `scrcpy_<字段>` 键在首次读取时搬迁到 JSON 文档，搬迁后不再回读旧键。
 */
object ScrcpySettingsStore {
    /** 全局配置的存储键（存储层会再加 `scrcpy_` 前缀）。 */
    const val GLOBAL_KEY = "settings"

    private const val DEVICE_KEY_PREFIX = "settings_"

    private val json = appConfigJson

    /** 按设备配置的存储键。 */
    fun deviceKey(deviceUuid: String): String = DEVICE_KEY_PREFIX + deviceUuid

    /**
     * 读取配置。
     *
     * @param deviceUuid 当前设备；为空时只返回全局字段
     */
    fun load(deviceUuid: String?): ScrcpySettings {
        val global = decode(AppPreferences.get(prefString(GLOBAL_KEY, PrefNamespace.SCRCPY), ""))
        if (deviceUuid.isNullOrBlank()) return global
        // 按设备字段存的是完整文档：全局字段以全局文档为准，避免两份全局值分叉
        val device = decode(AppPreferences.get(prefString(deviceKey(deviceUuid), PrefNamespace.SCRCPY), ""))
        return global.copy(
            devicePreference = device.devicePreference,
            adbTcpipModeEnabled = device.adbTcpipModeEnabled,
            adbAutoConnect = device.adbAutoConnect,
            unlockBeforeLaunch = device.unlockBeforeLaunch,
            unlockTimeout = device.unlockTimeout,
            unlockCommands = device.unlockCommands,
        )
    }

    /**
     * 保存配置。
     *
     * 全局字段写全局文档；按设备字段写设备文档，其中全局字段取当前全局文档，
     * 使设备文档始终是可直接回放的完整快照。
     *
     * @param deviceUuid 当前设备；为空时只写全局字段
     */
    fun save(
        deviceUuid: String?,
        settings: ScrcpySettings,
    ) {
        AppPreferences.set(prefString(GLOBAL_KEY, PrefNamespace.SCRCPY), encode(settings))
        if (deviceUuid.isNullOrBlank()) return
        AppPreferences.set(prefString(deviceKey(deviceUuid), PrefNamespace.SCRCPY), encode(settings))
    }

    /**
     * 把旧版逐键配置搬迁为 JSON 文档。
     *
     * 仅在全局文档为空且旧键存在时写入一份文档；重复调用幂等。
     */
    fun migrateLegacyIfNeeded() {
        if (AppPreferences.get(prefString(GLOBAL_KEY, PrefNamespace.SCRCPY), "").isNotBlank()) return
        if (!ScrcpyLegacySettings.isPresent()) return
        save(null, ScrcpyLegacySettings.load())
    }

    /** 序列化为存储文本。 */
    fun encode(settings: ScrcpySettings): String = json.encodeToString(ScrcpySettings.serializer(), settings)

    /** 解析存储文本；空文本或解析失败时返回默认配置。 */
    fun decode(raw: String): ScrcpySettings {
        if (raw.isBlank()) return ScrcpySettings()
        return runCatching { json.decodeFromString(ScrcpySettings.serializer(), raw) }.getOrDefault(
            ScrcpySettings(),
        )
    }
}
