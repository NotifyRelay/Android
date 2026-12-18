package com.xzyht.notifyrelay.shared.ui.pages.scrcpy

import androidx.compose.ui.graphics.vector.ImageVector
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.VirtualButtonAction
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.MoreCircle
import top.yukonga.miuix.kmp.icon.symbol.Notes
import top.yukonga.miuix.kmp.icon.symbol.Pin
import top.yukonga.miuix.kmp.icon.symbol.ScreenCapture
import top.yukonga.miuix.kmp.icon.symbol.VolumeOff
import top.yukonga.miuix.kmp.icon.symbol.VolumeUp
import top.yukonga.miuix.kmp.icon.symbol.ZoomOut
import top.yukonga.miuix.kmp.symbol.toImageVector

/**
 * 虚拟按钮的图标映射。
 *
 * 图标属于界面层，数据层的 [VirtualButtonAction] 只存标识与 keycode。
 */
fun virtualButtonIcon(action: VirtualButtonAction): ImageVector =
    when (action) {
        VirtualButtonAction.MORE -> MiuixIcons.Symbol.MoreCircle.toImageVector()
        VirtualButtonAction.HOME -> MiuixIcons.Symbol.HomeScreen.toImageVector()
        VirtualButtonAction.BACK -> MiuixIcons.Symbol.Back.toImageVector()
        VirtualButtonAction.APP_SWITCH -> MiuixIcons.Symbol.GridView.toImageVector()
        VirtualButtonAction.MENU -> MiuixIcons.Symbol.More.toImageVector()
        VirtualButtonAction.NOTIFICATION -> MiuixIcons.Symbol.Notes.toImageVector()
        VirtualButtonAction.VOLUME_UP -> MiuixIcons.Symbol.VolumeUp.toImageVector()
        VirtualButtonAction.VOLUME_DOWN -> MiuixIcons.Symbol.VolumeUp.toImageVector()
        VirtualButtonAction.VOLUME_MUTE -> MiuixIcons.Symbol.VolumeOff.toImageVector()
        VirtualButtonAction.POWER -> MiuixIcons.Symbol.Pin.toImageVector()
        VirtualButtonAction.SCREENSHOT -> MiuixIcons.Symbol.ScreenCapture.toImageVector()
        VirtualButtonAction.IME -> MiuixIcons.Symbol.MoreCircle.toImageVector()
        VirtualButtonAction.PIP -> MiuixIcons.Symbol.ZoomOut.toImageVector()
    }
