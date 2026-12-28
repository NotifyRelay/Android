package com.xzyht.notifyrelay.shared.ui.pages.devicelist

import com.xzyht.notifyrelay.domain.feature.device.model.DeviceTypePolicy
import com.xzyht.notifyrelay.domain.feature.media.MiPlayDeviceInfo
import com.xzyht.notifyrelay.domain.feature.media.MiPlayDeviceKind
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Car
import top.yukonga.miuix.kmp.icon.symbol.Computer
import top.yukonga.miuix.kmp.icon.symbol.Device
import top.yukonga.miuix.kmp.icon.symbol.MyDevice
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

/** NotifyRelay 音频设备按自身声明的设备类型取图标：PC 用 Computer，其余用 MyDevice。 */
fun nrAudioDeviceSymbol(deviceType: String?): VariableSymbol = if (DeviceTypePolicy.isPc(deviceType)) MiuixIcons.Symbol.Computer else MiuixIcons.Symbol.MyDevice

/** 发现音频设备的主体图标：IP 命中 NR 设备类型表时按 NR 类型，否则按音频宣告类型。 */
fun audioDeviceDisplaySymbol(
    device: MiPlayDeviceInfo,
    nrDeviceTypesByIp: Map<String, String>,
): VariableSymbol =
    if (nrDeviceTypesByIp.containsKey(device.ip)) {
        nrAudioDeviceSymbol(nrDeviceTypesByIp[device.ip])
    } else {
        audioDeviceSymbol(device.kind)
    }
