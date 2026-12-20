package com.xzyht.notifyrelay.shared.ui.pages.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpySettings
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.LocalScrcpySettingsPort
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.ScrcpySettingsPort
import com.xzyht.notifyrelay.shared.ui.common.layout.ScrollableTopAppBarPage
import com.xzyht.notifyrelay.shared.ui.navigation.LocalNavigator
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.GlobalSelectedDeviceHolder

/**
 * scrcpy 配置页容器。
 *
 * 统一 TopAppBar 与配置端口取用；端口缺失时直接报错，避免页面静默读到默认值。
 *
 * @param title 页面标题
 * @param onBack 返回动作
 * @param content 页面正文，参数为配置端口
 */
@Composable
fun ScrcpySettingsHost(
    title: String,
    onBack: () -> Unit,
    content: @Composable (ScrcpySettingsPort) -> Unit,
) {
    val settingsPort = requireNotNull(LocalScrcpySettingsPort.current) { "LocalScrcpySettingsPort 未提供" }
    ScrollableTopAppBarPage(title = title, onBack = onBack) { content(settingsPort) }
}

/**
 * 当前选中设备的 scrcpy 配置。
 *
 * 高级参数页与屏幕镜像设置页共用同一套流程：取全局选中设备、按设备键加载配置、
 * 切换设备时按新设备键重新加载。未选设备时读写全局配置。
 *
 * [ScrcpyDeviceSettings.update] 是唯一的写入口：同时更新组合状态并落盘。
 *
 * @param settingsPort 配置端口，通常由 [ScrcpySettingsHost] 提供。
 * @returns 设备 uuid、当前配置与写回函数。
 */
@Composable
fun rememberScrcpyDeviceSettings(settingsPort: ScrcpySettingsPort): ScrcpyDeviceSettings {
    val selectedDevice by GlobalSelectedDeviceHolder.current()
    val deviceUuid = selectedDevice?.uuid
    var settings by remember(deviceUuid, settingsPort) { mutableStateOf(settingsPort.load(deviceUuid)) }
    return ScrcpyDeviceSettings(
        deviceUuid = deviceUuid,
        settings = settings,
        update = { next ->
            settings = next
            settingsPort.save(deviceUuid, next)
        },
    )
}

/**
 * [rememberScrcpyDeviceSettings] 的结果。
 *
 * @param deviceUuid 当前选中的设备 uuid；未选设备时为 null。
 * @param settings 当前配置。
 * @param update 写回配置；同时更新组合状态与持久化。
 */
class ScrcpyDeviceSettings(
    val deviceUuid: String?,
    val settings: ScrcpySettings,
    val update: (ScrcpySettings) -> Unit,
)

/**
 * 屏幕镜像设置页的宿主骨架。
 *
 * 统一取导航器、以 [ScrcpySettingsHost] 提供标题与返回动作、读取当前设备配置，再交给正文；
 * 正文只需声明自己的设置项。
 *
 * @param title 页面标题。
 * @param content 页面正文，参数为当前设备配置与写回入口。
 */
@Composable
fun ScrcpySettingsPageHost(
    title: String,
    content: @Composable (ScrcpyDeviceSettings, ScrcpySettingsPort) -> Unit,
) {
    val navigator = LocalNavigator.current
    ScrcpySettingsHost(title = title, onBack = { navigator.pop() }) { settingsPort ->
        content(rememberScrcpyDeviceSettings(settingsPort), settingsPort)
    }
}
