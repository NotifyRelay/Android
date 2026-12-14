package com.xzyht.notifyrelay.shared.platform.port.system

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.xzyht.notifyrelay.shared.platform.port.clipboard.ClipboardSyncPort
import com.xzyht.notifyrelay.shared.platform.port.clipboard.LocalClipboardSyncPort
import com.xzyht.notifyrelay.shared.platform.port.file.FilePickerPort
import com.xzyht.notifyrelay.shared.platform.port.file.FileSharePort
import com.xzyht.notifyrelay.shared.platform.port.file.FileTransferHistoryPort
import com.xzyht.notifyrelay.shared.platform.port.file.LocalFilePickerPort
import com.xzyht.notifyrelay.shared.platform.port.file.LocalFileSharePort
import com.xzyht.notifyrelay.shared.platform.port.file.LocalFileTransferHistoryPort
import com.xzyht.notifyrelay.shared.ui.common.glass.AppGlass
import com.xzyht.notifyrelay.shared.ui.common.glass.rememberAppGlassEnabled

/**
 * 两端共有的界面端口实现。
 *
 * 平台在各自端口装载处构造这些实现后交给 [ProvideSharedUiPorts]，
 * 公共 provides 序列只在此处声明一次。
 *
 * @property toast 提示端口。
 * @property clipboard 剪贴板端口。
 * @property intentLaunch 外部打开端口。
 * @property theme 主题端口。
 * @property glassRender 玻璃渲染开关端口。
 * @property systemBar 系统栏端口。
 * @property bitmap 位图端口。
 * @property clipboardSync 剪贴板同步端口。
 * @property fileShare 文件通道端口。
 * @property fileTransferHistory 传输历史端口。
 * @property filePicker 文件选择器；可为 null。
 */
data class SharedUiPorts(
    val toast: ToastPort,
    val clipboard: ClipboardPort,
    val intentLaunch: IntentLaunchPort,
    val theme: ThemePort,
    val glassRender: GlassRenderPort,
    val systemBar: SystemBarPort,
    val bitmap: BitmapPort,
    val clipboardSync: ClipboardSyncPort?,
    val fileShare: FileSharePort?,
    val fileTransferHistory: FileTransferHistoryPort,
    val filePicker: FilePickerPort?,
)

/**
 * 提供两端共有的界面端口，平台特有的 provides 通过 [platformPorts] 追加。
 *
 * @param ports 公共端口实现。
 * @param platformPorts 平台特有端口的 provides 包装：接收公共外壳的 content。
 * @param content 需要读取端口的页面内容。
 */
@Composable
fun ProvideSharedUiPorts(
    ports: SharedUiPorts,
    platformPorts: @Composable (@Composable () -> Unit) -> Unit = { it() },
    content: @Composable () -> Unit,
) {
    platformPorts {
        CompositionLocalProvider(
            LocalToastPort provides ports.toast,
            LocalClipboardPort provides ports.clipboard,
            LocalIntentLaunchPort provides ports.intentLaunch,
            LocalThemePort provides ports.theme,
            LocalGlassRenderPort provides ports.glassRender,
            AppGlass.LocalEnabled provides rememberAppGlassEnabled(ports.glassRender),
            LocalSystemBarPort provides ports.systemBar,
            LocalBitmapPort provides ports.bitmap,
            LocalClipboardSyncPort provides ports.clipboardSync,
            LocalFileSharePort provides ports.fileShare,
            LocalFileTransferHistoryPort provides ports.fileTransferHistory,
            LocalFilePickerPort provides ports.filePicker,
            content = content,
        )
    }
}
