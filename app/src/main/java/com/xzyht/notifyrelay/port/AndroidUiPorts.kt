package com.xzyht.notifyrelay.port

import android.app.Activity
import android.content.Context
import android.graphics.drawable.Drawable
import android.view.View
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.net.toUri
import com.xzyht.notifyrelay.base.util.ClipboardUtils
import com.xzyht.notifyrelay.base.util.IntentUtils
import com.xzyht.notifyrelay.base.util.SystemBarUtils
import com.xzyht.notifyrelay.base.util.ThemeSettingsManager
import com.xzyht.notifyrelay.base.util.ToastUtils
import com.xzyht.notifyrelay.base.util.image.decodeImageBitmap
import com.xzyht.notifyrelay.base.util.image.toBitmapOrDefault
import com.xzyht.notifyrelay.feature.device.service.AndroidDevicePortsProvider
import com.xzyht.notifyrelay.feature.share.FileSharePortHolder
import com.xzyht.notifyrelay.port.appslist.AndroidAppLaunchPort
import com.xzyht.notifyrelay.port.clipboard.AndroidClipboardSyncPort
import com.xzyht.notifyrelay.port.clipboard.AndroidFcitxPairingPort
import com.xzyht.notifyrelay.port.device.AndroidDeviceListPort
import com.xzyht.notifyrelay.port.device.AndroidMainScreenPort
import com.xzyht.notifyrelay.port.device.AndroidPreferencePort
import com.xzyht.notifyrelay.port.device.AndroidSettingsPort
import com.xzyht.notifyrelay.port.file.AndroidImageDecodePort
import com.xzyht.notifyrelay.port.media.AndroidDisplayPort
import com.xzyht.notifyrelay.port.notification.AndroidNotificationActionPort
import com.xzyht.notifyrelay.port.superisland.AndroidSuperIslandDisplayPort
import com.xzyht.notifyrelay.shared.feature.device.viewmodel.LocalDevicePortsProvider
import com.xzyht.notifyrelay.shared.platform.port.clipboard.LocalClipboardSyncPort
import com.xzyht.notifyrelay.shared.platform.port.clipboard.LocalFcitxPairingPort
import com.xzyht.notifyrelay.shared.platform.port.file.FilePickerPort
import com.xzyht.notifyrelay.shared.platform.port.file.LocalFilePickerPort
import com.xzyht.notifyrelay.shared.platform.port.file.LocalFileSharePort
import com.xzyht.notifyrelay.shared.platform.port.file.LocalFileTransferHistoryPort
import com.xzyht.notifyrelay.shared.platform.port.file.StoredFileTransferHistoryPort
import com.xzyht.notifyrelay.shared.platform.port.system.BitmapPort
import com.xzyht.notifyrelay.shared.platform.port.system.ClipboardPort
import com.xzyht.notifyrelay.shared.platform.port.system.GlassRenderPortBase
import com.xzyht.notifyrelay.shared.platform.port.system.IntentLaunchPort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalBitmapPort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalClipboardPort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalGlassRenderPort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalImageDecodePort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalIntentLaunchPort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalPreferencePort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalSuperIslandDisplayPort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalSystemBarPort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalThemePort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalToastPort
import com.xzyht.notifyrelay.shared.platform.port.system.SystemBarPort
import com.xzyht.notifyrelay.shared.platform.port.system.ThemePort
import com.xzyht.notifyrelay.shared.platform.port.system.ToastPort
import com.xzyht.notifyrelay.shared.ui.common.glass.AppGlass
import com.xzyht.notifyrelay.shared.ui.common.glass.rememberAppGlassEnabled
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.LocalDeviceListPort
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.LocalMainScreenPort
import com.xzyht.notifyrelay.shared.ui.pages.history.LocalNotificationActionPort
import com.xzyht.notifyrelay.shared.ui.pages.remoteapps.LocalAppLaunchPort
import com.xzyht.notifyrelay.shared.ui.pages.remoteapps.LocalDisplayPort
import com.xzyht.notifyrelay.shared.ui.pages.settings.LocalSettingsPort
import com.xzyht.notifyrelay.ui.activity.MainActivity

private class AndroidToastPort(
    private val context: Context,
) : ToastPort {
    override fun short(message: String) = ToastUtils.showShortToast(context, message)

    override fun long(message: String) = ToastUtils.showLongToast(context, message)
}

private class AndroidClipboardPort(
    private val context: Context,
) : ClipboardPort {
    override fun copyText(
        label: String,
        text: String,
    ): Boolean = ClipboardUtils.copyText(context, label, text)
}

private class AndroidIntentLaunchPort(
    private val context: Context,
) : IntentLaunchPort {
    override fun startAction(
        action: String,
        data: String?,
        addNewTaskFlag: Boolean,
    ) {
        IntentUtils.startActivity(context, action, data?.toUri(), addNewTaskFlag)
    }
}

private class AndroidThemePort(
    private val context: Context,
) : ThemePort {
    /** 端口侧回调到注册时创建的监听实例；移除必须复用同一实例。 */
    private val listeners = mutableMapOf<(Int) -> Unit, ThemeSettingsManager.ThemeChangeListener>()

    override fun currentIndex(): Int = ThemeSettingsManager.getThemeBaseIndex(context)

    override fun setIndex(index: Int) = ThemeSettingsManager.setThemeBaseIndex(context, index)

    override fun addListener(listener: (Int) -> Unit) {
        val handle = ThemeSettingsManager.ThemeChangeListener { listener(it) }
        listeners[listener] = handle
        ThemeSettingsManager.addThemeChangeListener(context, handle)
    }

    override fun removeListener(listener: (Int) -> Unit) {
        listeners.remove(listener)?.let { ThemeSettingsManager.removeThemeChangeListener(context, it) }
    }
}

/**
 * Android 玻璃渲染开关：持久化到共享偏好，变化时通知监听者。
 *
 * 监听者由采样宿主注册，开关切换后立即重建录制层。
 */
private class AndroidGlassRenderPort(
    private val context: Context,
) : GlassRenderPortBase(
        readEnabled = { ThemeSettingsManager.isGlassRenderEnabled(context) },
        writeEnabled = { ThemeSettingsManager.setGlassRenderEnabled(context, it) },
    )

private class AndroidSystemBarPort(
    private val view: View,
) : SystemBarPort {
    override fun setStatusBarColor(
        color: Int,
        animate: Boolean,
    ) {
        (view.parent as? View)?.let { }
        val window = (view.context as? Activity)?.window ?: return
        SystemBarUtils.setStatusBarColor(window, color, animate)
    }

    override fun setNavigationBarColor(
        color: Int,
        animate: Boolean,
    ) {
        val window = (view.context as? Activity)?.window ?: return
        SystemBarUtils.setNavigationBarColor(window, color, animate)
    }
}

private object AndroidBitmapPort : BitmapPort {
    override fun drawableToBitmap(
        drawable: Any,
        fallbackSize: Int,
    ): Any = (drawable as Drawable).toBitmapOrDefault(fallbackSize)

    override fun decodeByteArray(bytes: ByteArray): ImageBitmap? = decodeImageBitmap(bytes)
}

/**
 * 为 [content] 提供全部界面端口。宿主 Activity 的内容根需以此包裹一层。
 *
 * @param filePicker 本机文件选取入口：选择器的 ActivityResult 回调挂在宿主 Activity 上，
 *   端口实例因此由宿主构造后传入
 */
@Composable
fun ProvideAndroidUiPorts(
    filePicker: FilePickerPort? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val clipboardSync = remember(context) { AndroidClipboardSyncPort(context) }
    val fcitxPairing = remember(context) { AndroidFcitxPairingPort(context) }
    val glassRenderPort = remember(context) { AndroidGlassRenderPort(context) }
    CompositionLocalProvider(
        LocalToastPort provides AndroidToastPort(context),
        LocalClipboardPort provides AndroidClipboardPort(context),
        LocalIntentLaunchPort provides AndroidIntentLaunchPort(context),
        LocalThemePort provides AndroidThemePort(context),
        LocalGlassRenderPort provides glassRenderPort,
        AppGlass.LocalEnabled provides rememberAppGlassEnabled(glassRenderPort),
        LocalSystemBarPort provides AndroidSystemBarPort(view),
        LocalBitmapPort provides AndroidBitmapPort,
        LocalDisplayPort provides AndroidDisplayPort(context),
        LocalAppLaunchPort provides AndroidAppLaunchPort(context),
        LocalDeviceListPort provides AndroidDeviceListPort(context),
        LocalDevicePortsProvider provides AndroidDevicePortsProvider(context),
        LocalSettingsPort provides AndroidSettingsPort(),
        LocalMainScreenPort provides AndroidMainScreenPort(context, LocalActivity.current as? MainActivity),
        LocalPreferencePort provides AndroidPreferencePort,
        LocalNotificationActionPort provides AndroidNotificationActionPort(context),
        LocalImageDecodePort provides AndroidImageDecodePort(context),
        LocalSuperIslandDisplayPort provides AndroidSuperIslandDisplayPort(context),
        LocalFileSharePort provides (FileSharePortHolder.port ?: error("FileSharePort 未初始化")),
        LocalFileTransferHistoryPort provides StoredFileTransferHistoryPort,
        LocalFilePickerPort provides filePicker,
        LocalClipboardSyncPort provides clipboardSync,
        LocalFcitxPairingPort provides fcitxPairing,
        content = content,
    )
}
