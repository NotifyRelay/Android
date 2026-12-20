package com.xzyht.notifyrelay.domain.feature.device.model

/**
 * 设备类型的平台无关判定。
 *
 * 设备类型由 Rust core 快照给出，大小写不统一；此处做唯一一次归一，
 * 平台端不再各自比较字面量。
 */
object DeviceTypePolicy {
    /** 桌面端设备类型标识。 */
    const val PC = "pc"

    /** 是否为 PC 设备；空值与未知类型都不算 PC。 */
    fun isPc(deviceType: String?): Boolean = deviceType?.trim()?.lowercase() == PC
}
