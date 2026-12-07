package com.xzyht.notifyrelay.desktop.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import com.xzyht.notifyrelay.base.util.image.decodeImageBitmap
import com.xzyht.notifyrelay.data.Storage
import com.xzyht.notifyrelay.desktop.DataLayerDesktop
import com.xzyht.notifyrelay.desktop.platform.clipboard.Win32Clipboard
import com.xzyht.notifyrelay.desktop.platform.file.DesktopFilePickerPort
import com.xzyht.notifyrelay.desktop.platform.scrcpy.DesktopScrcpySessionPort
import com.xzyht.notifyrelay.desktop.platform.scrcpy.DesktopScrcpySettingsPort
import com.xzyht.notifyrelay.desktop.platform.window.DesktopToastHost
import com.xzyht.notifyrelay.shared.platform.port.clipboard.LocalClipboardSyncPort
import com.xzyht.notifyrelay.shared.platform.port.file.LocalFilePickerPort
import com.xzyht.notifyrelay.shared.platform.port.file.LocalFileSharePort
import com.xzyht.notifyrelay.shared.platform.port.file.LocalFileTransferHistoryPort
import com.xzyht.notifyrelay.shared.platform.port.file.StoredFileTransferHistoryPort
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.LocalScrcpySessionPort
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.LocalScrcpySettingsPort
import com.xzyht.notifyrelay.shared.platform.port.system.BitmapPort
import com.xzyht.notifyrelay.shared.platform.port.system.ClipboardPort
import com.xzyht.notifyrelay.shared.platform.port.system.GlassRenderPortBase
import com.xzyht.notifyrelay.shared.platform.port.system.IntentLaunchPort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalBitmapPort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalClipboardPort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalGlassRenderPort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalIntentLaunchPort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalSystemBarPort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalThemePort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalToastPort
import com.xzyht.notifyrelay.shared.platform.port.system.SystemBarPort
import com.xzyht.notifyrelay.shared.platform.port.system.ThemeBaseIndex
import com.xzyht.notifyrelay.shared.platform.port.system.ThemePort
import com.xzyht.notifyrelay.shared.platform.port.system.ToastPort
import com.xzyht.notifyrelay.shared.ui.common.glass.AppGlass
import com.xzyht.notifyrelay.shared.ui.common.glass.rememberAppGlassEnabled
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.net.URI

/** 桌面端提示：经主窗口的 Miuix Snackbar 展示（见 [DesktopToastHost]）。 */
private object DesktopToastPort : ToastPort {
    override fun short(message: String) {
        DesktopToastHost.show(message, DesktopToastHost.Duration.SHORT)
    }

    override fun long(message: String) {
        DesktopToastHost.show(message, DesktopToastHost.Duration.LONG)
    }
}

/** 桌面端剪贴板：文本经 [Win32Clipboard] 直写，绕开 AWT 的 LF→CRLF 转换。 */
private object DesktopClipboardPort : ClipboardPort {
    override fun copyText(
        label: String,
        text: String,
    ): Boolean {
        if (Win32Clipboard.isAvailable()) return Win32Clipboard.writeText(text)
        return runCatching {
            Toolkit
                .getDefaultToolkit()
                .systemClipboard
                .setContents(StringSelection(Win32Clipboard.normalizeNewlines(text)), null)
            true
        }.getOrDefault(false)
    }
}

/**
 * 桌面端外部打开。
 *
 * 现有调用点只来自「打开链接 / 打开目录」一类动作，桌面端统一交给系统默认程序处理；
 * adb 与 scrcpy 的路径相关跳转在接入这两个能力时再补 action 映射。
 */
private object DesktopIntentLaunchPort : IntentLaunchPort {
    override fun startAction(
        action: String,
        data: String?,
        addNewTaskFlag: Boolean,
    ) {
        if (data.isNullOrBlank()) return
        val opened =
            runCatching {
                val desktop = Desktop.getDesktop()
                if (!desktop.isSupported(Desktop.Action.BROWSE)) return@runCatching false
                desktop.browse(URI(data))
                true
            }.getOrDefault(false)
        if (!opened) {
            DesktopToastHost.show("无法打开链接：" + data, DesktopToastHost.Duration.LONG)
        }
    }
}

/** 桌面端主题：索引持久化到公共端 Storage，变化时分发监听。 */
internal object DesktopThemePort : ThemePort {
    private const val KEY_THEME_BASE_INDEX = "theme_base_index"

    private var index = Storage.getInt(KEY_THEME_BASE_INDEX, ThemeBaseIndex.FOLLOW_SYSTEM)
    private val listeners = mutableListOf<(Int) -> Unit>()

    override fun currentIndex(): Int = index

    override fun setIndex(index: Int) {
        val next = index.coerceIn(ThemeBaseIndex.FOLLOW_SYSTEM, ThemeBaseIndex.DARK)
        if (next == this.index) return
        this.index = next
        Storage.putInt(KEY_THEME_BASE_INDEX, next)
        listeners.forEach { it(next) }
    }

    override fun addListener(listener: (Int) -> Unit) {
        listeners.add(listener)
    }

    override fun removeListener(listener: (Int) -> Unit) {
        listeners.remove(listener)
    }
}

/** 桌面端玻璃渲染开关的存储键。 */
private const val KEY_GLASS_RENDER_ENABLED = "glass_render_enabled"

/** 桌面端玻璃渲染开关：持久化到公共端 Storage，默认关闭。 */
internal object DesktopGlassRenderPort : GlassRenderPortBase(
    readEnabled = { Storage.getBoolean(KEY_GLASS_RENDER_ENABLED, false) },
    writeEnabled = { Storage.putBoolean(KEY_GLASS_RENDER_ENABLED, it) },
)

/** 桌面端系统栏：无对应概念，空实现。 */
private object DesktopSystemBarPort : SystemBarPort {
    override fun setStatusBarColor(
        color: Int,
        animate: Boolean,
    ) = Unit

    override fun setNavigationBarColor(
        color: Int,
        animate: Boolean,
    ) = Unit
}

/**
 * 桌面端位图端口。
 *
 * 解码统一走 [decodeImageBitmap]（公共实现，平台后端为 Skia）；
 * [drawableToBitmap] 在桌面端没有 Drawable 概念：入参为字节数组时按字节解码，其余原样返回。
 */
private object DesktopBitmapPort : BitmapPort {
    override fun drawableToBitmap(
        drawable: Any,
        fallbackSize: Int,
    ): Any =
        when (drawable) {
            is ByteArray -> decodeImageBitmap(drawable) ?: drawable
            else -> drawable
        }

    override fun decodeByteArray(bytes: ByteArray): ImageBitmap? = decodeImageBitmap(bytes)
}

/**
 * 为 [content] 提供桌面端全部界面端口。
 *
 * @param showWindow 把主窗口带到前台；文件选取与拖放共用
 */
@Composable
fun ProvideDesktopUiPorts(
    showWindow: () -> Unit,
    content: @Composable () -> Unit,
) {
    val filePicker = remember(showWindow) { DesktopFilePickerPort(showWindow) }
    CompositionLocalProvider(
        LocalToastPort provides DesktopToastPort,
        LocalClipboardPort provides DesktopClipboardPort,
        LocalIntentLaunchPort provides DesktopIntentLaunchPort,
        LocalThemePort provides DesktopThemePort,
        LocalGlassRenderPort provides DesktopGlassRenderPort,
        AppGlass.LocalEnabled provides rememberAppGlassEnabled(DesktopGlassRenderPort),
        LocalSystemBarPort provides DesktopSystemBarPort,
        LocalBitmapPort provides DesktopBitmapPort,
        LocalClipboardSyncPort provides DataLayerDesktop.clipboardSync,
        LocalFileSharePort provides DataLayerDesktop.fileShare,
        LocalFileTransferHistoryPort provides StoredFileTransferHistoryPort,
        LocalFilePickerPort provides filePicker,
        LocalScrcpySettingsPort provides DesktopScrcpySettingsPort,
        LocalScrcpySessionPort provides DesktopScrcpySessionPort,
        content = content,
    )
}
