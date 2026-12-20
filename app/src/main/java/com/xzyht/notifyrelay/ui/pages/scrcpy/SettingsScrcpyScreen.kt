package com.xzyht.notifyrelay.ui.pages.scrcpy

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.xzyht.notifyrelay.port.scrcpy.AndroidScrcpySettingsPort
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.LocalScrcpySettingsPort
import com.xzyht.notifyrelay.shared.ui.pages.scrcpy.ScrcpySettingsPage
import com.xzyht.notifyrelay.shared.ui.pages.scrcpy.ScrcpyVirtualButtonOrderPage

/**
 * 屏幕镜像设置子页。
 *
 * 提供配置端口后渲染共享设置页。server jar 选择器的回调只在本页闭合一次：
 * 选中结果交给页面自己的保存路径，本页不重复写配置。
 */
@Composable
fun SettingsScrcpyScreen() {
    val context = LocalContext.current
    val pending = remember { mutableStateOf<((String?) -> Unit)?>(null) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val callback = pending.value
            pending.value = null
            if (uri != null) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
            }
            callback?.invoke(uri?.toString())
        }
    val launch =
        rememberUpdatedState {
            launcher.launch(arrayOf("application/java-archive", "application/octet-stream", "*/*"))
        }
    val port =
        remember {
            AndroidScrcpySettingsPort { callback ->
                pending.value = callback
                launch.value()
            }
        }
    CompositionLocalProvider(LocalScrcpySettingsPort provides port) {
        ScrcpySettingsPage()
    }
}

/** 屏幕镜像-虚拟按钮排序子页。 */
@Composable
fun SettingsScrcpyVirtualButtonsScreen() {
    val port = remember { AndroidScrcpySettingsPort { it(null) } }
    CompositionLocalProvider(LocalScrcpySettingsPort provides port) {
        ScrcpyVirtualButtonOrderPage()
    }
}
