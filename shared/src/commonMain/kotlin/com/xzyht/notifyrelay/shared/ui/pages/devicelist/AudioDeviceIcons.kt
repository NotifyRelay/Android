package com.xzyht.notifyrelay.shared.ui.pages.devicelist

import com.xzyht.notifyrelay.domain.feature.media.MiPlayDeviceKind
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Car
import top.yukonga.miuix.kmp.icon.symbol.Device
import top.yukonga.miuix.kmp.icon.symbol.PadDevice
import top.yukonga.miuix.kmp.icon.symbol.SmartSpeakerWithScreen
import top.yukonga.miuix.kmp.icon.symbol.StereoSpeaker
import top.yukonga.miuix.kmp.icon.symbol.Tv
import top.yukonga.miuix.kmp.symbol.VariableSymbol

/** 音频设备宣告类型对应的主体图标。 */
fun audioDeviceSymbol(kind: MiPlayDeviceKind): VariableSymbol =
    when (kind) {
        MiPlayDeviceKind.SPEAKER, MiPlayDeviceKind.RENDERER -> MiuixIcons.Symbol.StereoSpeaker
        MiPlayDeviceKind.TELEVISION -> MiuixIcons.Symbol.Tv
        MiPlayDeviceKind.DISPLAY_SPEAKER -> MiuixIcons.Symbol.SmartSpeakerWithScreen
        MiPlayDeviceKind.TABLET -> MiuixIcons.Symbol.PadDevice
        MiPlayDeviceKind.VEHICLE -> MiuixIcons.Symbol.Car
        else -> MiuixIcons.Symbol.Device
    }
