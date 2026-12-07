package com.xzyht.notifyrelay.shared.ui.pages.scrcpy

import androidx.compose.ui.graphics.vector.ImageVector
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.VirtualButtonAction
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.icon.extended.GridView
import top.yukonga.miuix.kmp.icon.extended.Home
import top.yukonga.miuix.kmp.icon.extended.More
import top.yukonga.miuix.kmp.icon.extended.MoreCircle
import top.yukonga.miuix.kmp.icon.extended.Notes
import top.yukonga.miuix.kmp.icon.extended.Pin
import top.yukonga.miuix.kmp.icon.extended.ScreenCapture
import top.yukonga.miuix.kmp.icon.extended.VolumeOff
import top.yukonga.miuix.kmp.icon.extended.VolumeUp
import top.yukonga.miuix.kmp.icon.extended.ZoomOut

/**
 * 虚拟按钮的图标映射。
 *
 * 图标属于界面层，数据层的 [VirtualButtonAction] 只存标识与 keycode。
 */
fun virtualButtonIcon(action: VirtualButtonAction): ImageVector =
    when (action) {
        VirtualButtonAction.MORE -> MiuixIcons.MoreCircle
        VirtualButtonAction.HOME -> MiuixIcons.Home
        VirtualButtonAction.BACK -> MiuixIcons.Back
        VirtualButtonAction.APP_SWITCH -> MiuixIcons.GridView
        VirtualButtonAction.MENU -> MiuixIcons.More
        VirtualButtonAction.NOTIFICATION -> MiuixIcons.Notes
        VirtualButtonAction.VOLUME_UP -> MiuixIcons.VolumeUp
        VirtualButtonAction.VOLUME_DOWN -> MiuixIcons.VolumeUp
        VirtualButtonAction.VOLUME_MUTE -> MiuixIcons.VolumeOff
        VirtualButtonAction.POWER -> MiuixIcons.Pin
        VirtualButtonAction.SCREENSHOT -> MiuixIcons.ScreenCapture
        VirtualButtonAction.IME -> MiuixIcons.MoreCircle
        VirtualButtonAction.PIP -> MiuixIcons.ZoomOut
    }
