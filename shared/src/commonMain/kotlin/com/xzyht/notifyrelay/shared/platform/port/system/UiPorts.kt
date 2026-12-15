package com.xzyht.notifyrelay.shared.platform.port.system

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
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

/** 轻量提示端口。 */
interface ToastPort {
    fun short(message: String)

    fun long(message: String)
}

/** 剪贴板写入端口。 */
interface ClipboardPort {
    fun copyText(
        label: String,
        text: String,
    ): Boolean
}

/** 界面跳转端口（以 action 启动系统界面）。 */
interface IntentLaunchPort {
    fun startAction(
        action: String,
        data: String? = null,
        addNewTaskFlag: Boolean = false,
    )
}

/** 主题设置读写端口。 */
interface ThemePort {
    /** 当前主题基准索引（0 跟随系统 / 1 浅色 / 2 深色）。 */
    fun currentIndex(): Int

    fun setIndex(index: Int)

    fun addListener(listener: (Int) -> Unit)

    fun removeListener(listener: (Int) -> Unit)
}

/**
 * 玻璃渲染开关读写端口。
 *
 * 玻璃渲染的 Backdrop 采样与着色器开销显著，因此默认关闭，由用户在外观设置中显式开启。
 * 两个平台实现各自持久化该值，默认均为关闭。
 *
 * 开关变化经监听通知：采样宿主据此重建录制层，界面随即在两种形态间切换。
 */
interface GlassRenderPort {
    /** 当前是否启用玻璃渲染。 */
    fun enabled(): Boolean

    /** 设置玻璃渲染开关；实现须在值变化后通知监听者。 */
    fun setEnabled(enabled: Boolean)

    /** 注册开关变化监听；同一监听对象只会被通知一次。 */
    fun addListener(listener: () -> Unit)

    /** 注销开关变化监听。 */
    fun removeListener(listener: () -> Unit)
}

/** 主题基准索引取值。 */
object ThemeBaseIndex {
    const val FOLLOW_SYSTEM = 0
    const val LIGHT = 1
    const val DARK = 2
}

/** 系统栏颜色端口。 */
interface SystemBarPort {
    fun setStatusBarColor(
        color: Int,
        animate: Boolean = false,
    )

    fun setNavigationBarColor(
        color: Int,
        animate: Boolean = false,
    )
}

/** 位图转换端口（Drawable → 平台位图）。 */
interface BitmapPort {
    /** 把平台 Drawable 转为平台位图；intrinsic 非正数时使用兜底边长。 */
    fun drawableToBitmap(
        drawable: Any,
        fallbackSize: Int = 96,
    ): Any

    /** 解码图片字节为位图；失败返回 null。 */
    fun decodeByteArray(bytes: ByteArray): ImageBitmap?
}

/** 默认值均为不可用实现，宿主须在启动时覆盖。 */
val LocalToastPort =
    staticCompositionLocalOf<ToastPort> {
        error("LocalToastPort 未提供")
    }

val LocalClipboardPort =
    staticCompositionLocalOf<ClipboardPort> {
        error("LocalClipboardPort 未提供")
    }

val LocalIntentLaunchPort =
    staticCompositionLocalOf<IntentLaunchPort> {
        error("LocalIntentLaunchPort 未提供")
    }

val LocalThemePort =
    staticCompositionLocalOf<ThemePort> {
        error("LocalThemePort 未提供")
    }

/**
 * 玻璃渲染开关的公共实现骨架。
 *
 * 两端各自提供开关值的读写与持久化，监听者的登记与通知由本类统一承担，
 * 避免同一份通知机制在两端各写一遍。
 *
 * @param readEnabled 读取当前开关值。
 * @param writeEnabled 持久化新的开关值。
 */
abstract class GlassRenderPortBase(
    private val readEnabled: () -> Boolean,
    private val writeEnabled: (Boolean) -> Unit,
) : GlassRenderPort {
    private val listeners = mutableSetOf<() -> Unit>()

    /** 当前开关值；由 [readEnabled] 给出。 */
    override fun enabled(): Boolean = readEnabled()

    /** 写入开关值并通知监听者；值未变化时不通知。 */
    override fun setEnabled(enabled: Boolean) {
        if (readEnabled() == enabled) return
        writeEnabled(enabled)
        listeners.toList().forEach { it() }
    }

    override fun addListener(listener: () -> Unit) {
        listeners.add(listener)
    }

    override fun removeListener(listener: () -> Unit) {
        listeners.remove(listener)
    }
}

val LocalGlassRenderPort =
    staticCompositionLocalOf<GlassRenderPort> {
        error("LocalGlassRenderPort 未提供")
    }

val LocalSystemBarPort =
    staticCompositionLocalOf<SystemBarPort> {
        error("LocalSystemBarPort 未提供")
    }

val LocalBitmapPort =
    staticCompositionLocalOf<BitmapPort> {
        error("LocalBitmapPort 未提供")
    }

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

/**
 * 平台端口注册清单执行器。
 *
 * 两端组合根按同一顺序提交「注册项 → 平台实现」的注册动作；清单集中声明、统一执行，
 * 避免在各组合根散落逐条 install 调用。
 *
 * @param steps 注册动作，按声明顺序执行一次。
 */
class PlatformPortInstaller(
    private val steps: List<() -> Unit>,
) {
    /** 依次执行全部注册动作。 */
    fun install() {
        steps.forEach { it() }
    }
}
