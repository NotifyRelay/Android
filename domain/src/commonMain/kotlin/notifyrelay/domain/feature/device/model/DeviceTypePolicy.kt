package notifyrelay.domain.feature.device.model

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

/**
 * 投屏目标的展示名兜底。
 *
 * 首选两端共用的设备显示名，其次设备型号，最后连接序列号（或地址）；
 * 全部为空时给占位文案。两端拼接展示名一律经此函数，不再各写一条兜底链。
 */
fun scrcpyDisplayName(
    deviceName: String?,
    model: String? = null,
    fallback: String? = null,
): String {
    val resolved =
        listOf(deviceName, model, fallback)
            .firstOrNull { !it.isNullOrBlank() }
            ?.trim()
    return resolved ?: "未命名设备"
}
