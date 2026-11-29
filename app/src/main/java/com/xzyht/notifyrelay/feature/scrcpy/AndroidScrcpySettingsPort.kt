package com.xzyht.notifyrelay.feature.scrcpy

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import notifyrelay.base.log.Logger
import notifyrelay.data.config.ScrcpySettings
import notifyrelay.data.config.ScrcpySettingsStore
import notifyrelay.shared.ui.port.ScrcpySettingsPort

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

/**
 * 取得 server jar 选择器的启动入口，并把选中结果持久化为可长期读取的 URI 权限。
 *
 * @param onPicked 选择完成回调；取消时参数为 null
 */
@Composable
fun rememberServerJarPicker(onPicked: (String?) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri == null) {
                onPicked(null)
                return@rememberLauncherForActivityResult
            }
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }.onFailure { error -> Logger.e("ScrcpySettingsPort", "取得 URI 权限失败: uri=" + uri, error) }
            onPicked(uri.toString())
        }
    return remember(launcher) {
        { launcher.launch(arrayOf("application/java-archive", "application/octet-stream", "*/*")) }
    }
}
