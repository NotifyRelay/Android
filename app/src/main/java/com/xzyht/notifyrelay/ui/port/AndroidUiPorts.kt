package com.xzyht.notifyrelay.ui.port

import android.content.Context
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.net.toUri
import com.xzyht.notifyrelay.feature.appslist.launch.AndroidAppLaunchPort
import com.xzyht.notifyrelay.feature.device.AndroidDeviceListPort
import com.xzyht.notifyrelay.feature.device.service.AndroidDevicePortsProvider
import com.xzyht.notifyrelay.feature.display.AndroidDisplayPort
import com.xzyht.notifyrelay.feature.image.AndroidImageDecodePort
import com.xzyht.notifyrelay.feature.notification.history.AndroidNotificationActionPort
import com.xzyht.notifyrelay.feature.notification.history.AndroidSuperIslandDisplayPort
import com.xzyht.notifyrelay.feature.preference.AndroidPreferencePort
import com.xzyht.notifyrelay.feature.settings.AndroidSettingsPort
import com.xzyht.notifyrelay.feature.share.FileSharePortHolder
import com.xzyht.notifyrelay.feature.ui.AndroidMainScreenPort
import com.xzyht.notifyrelay.ui.activity.MainActivity
import notifyrelay.base.util.ClipboardUtils
import notifyrelay.base.util.IntentUtils
import notifyrelay.base.util.SystemBarUtils
import notifyrelay.base.util.ThemeSettingsManager
import notifyrelay.base.util.ToastUtils
import notifyrelay.base.util.image.toBitmapOrDefault
import notifyrelay.shared.ui.common.AppGlass
import notifyrelay.shared.ui.common.rememberAppGlassEnabled
import notifyrelay.shared.ui.pages.history.LocalNotificationActionPort
import notifyrelay.shared.ui.pages.remoteapps.LocalAppLaunchPort
import notifyrelay.shared.ui.pages.remoteapps.LocalDisplayPort
import notifyrelay.shared.ui.port.BitmapPort
import notifyrelay.shared.ui.port.ClipboardPort
import notifyrelay.shared.ui.port.GlassRenderPortBase
import notifyrelay.shared.ui.port.IntentLaunchPort
import notifyrelay.shared.ui.port.LocalBitmapPort
import notifyrelay.shared.ui.port.LocalClipboardPort
import notifyrelay.shared.ui.port.LocalClipboardSyncPort
import notifyrelay.shared.ui.port.LocalFcitxPairingPort
import notifyrelay.shared.ui.port.LocalFilePickerPort
import notifyrelay.shared.ui.port.LocalFileSharePort
import notifyrelay.shared.ui.port.LocalFileTransferHistoryPort
import notifyrelay.shared.ui.port.LocalGlassRenderPort
import notifyrelay.shared.ui.port.LocalImageDecodePort
import notifyrelay.shared.ui.port.LocalIntentLaunchPort
import notifyrelay.shared.ui.port.LocalPreferencePort
import notifyrelay.shared.ui.port.LocalSuperIslandDisplayPort
import notifyrelay.shared.ui.port.LocalSystemBarPort
import notifyrelay.shared.ui.port.LocalThemePort
import notifyrelay.shared.ui.port.LocalToastPort
import notifyrelay.shared.ui.port.StoredFileTransferHistoryPort
import notifyrelay.shared.ui.port.SystemBarPort
import notifyrelay.shared.ui.port.ThemePort
import notifyrelay.shared.ui.port.ToastPort
import notifyrelay.shared.ui.screen.LocalMainScreenPort
import notifyrelay.shared.ui.screen.LocalSettingsPort
import notifyrelay.shared.ui.screen.devicelist.LocalDeviceListPort
import notifyrelay.shared.ui.viewmodel.LocalDevicePortsProvider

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
    private val view: android.view.View,
) : SystemBarPort {
    override fun setStatusBarColor(
        color: Int,
        animate: Boolean,
    ) {
        (view.parent as? android.view.View)?.let { }
        val window = (view.context as? android.app.Activity)?.window ?: return
        SystemBarUtils.setStatusBarColor(window, color, animate)
    }

    override fun setNavigationBarColor(
        color: Int,
        animate: Boolean,
    ) {
        val window = (view.context as? android.app.Activity)?.window ?: return
        SystemBarUtils.setNavigationBarColor(window, color, animate)
    }
}

private object AndroidBitmapPort : BitmapPort {
    override fun drawableToBitmap(
        drawable: Any,
        fallbackSize: Int,
    ): Any = (drawable as android.graphics.drawable.Drawable).toBitmapOrDefault(fallbackSize)

    override fun decodeByteArray(bytes: ByteArray): androidx.compose.ui.graphics.ImageBitmap? = notifyrelay.base.util.decodeImageBitmap(bytes)
}

/**
 * 为 [content] 提供全部界面端口。宿主 Activity 的内容根需以此包裹一层。
 *
 * @param filePicker 本机文件选取入口：选择器的 ActivityResult 回调挂在宿主 Activity 上，
 *   端口实例因此由宿主构造后传入
 */
@Composable
fun ProvideAndroidUiPorts(
    filePicker: notifyrelay.shared.ui.port.FilePickerPort? = null,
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
