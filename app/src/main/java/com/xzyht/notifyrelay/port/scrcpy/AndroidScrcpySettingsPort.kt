package com.xzyht.notifyrelay.port.scrcpy

import com.xzyht.notifyrelay.data.config.ScrcpySettingsStore
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpySettings
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.ScrcpySettingsPort

/**
 * Android 端 scrcpy 配置端口。
 *
 * 配置读写直接落到 [ScrcpySettingsStore]；server jar 选择经系统文档选择器完成，
 * 结果写回配置的 [ScrcpySettings.customServerUri]。
 *
 * @param onPickServerJar 触发文件选择；由宿主在组合期提供，回调里返回所选 URI 文本
 */
class AndroidScrcpySettingsPort(
    private val onPickServerJar: ((String?) -> Unit) -> Unit,
) : ScrcpySettingsPort {
    override fun load(deviceUuid: String?): ScrcpySettings = ScrcpySettingsStore.load(deviceUuid)

    override fun save(
        deviceUuid: String?,
        settings: ScrcpySettings,
    ) = ScrcpySettingsStore.save(deviceUuid, settings)

    override fun pickServerJar(onPicked: (String?) -> Unit) = onPickServerJar(onPicked)
}
