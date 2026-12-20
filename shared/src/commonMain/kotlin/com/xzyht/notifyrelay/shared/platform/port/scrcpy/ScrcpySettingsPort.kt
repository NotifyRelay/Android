package com.xzyht.notifyrelay.shared.platform.port.scrcpy

import androidx.compose.runtime.staticCompositionLocalOf
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpySettings

/**
 * scrcpy 配置读写端口。
 *
 * 页面只经此读写配置与工具路径；实现由平台侧提供，两端都落到
 * [com.xzyht.notifyrelay.data.config.ScrcpySettingsStore]，差异在于工具路径与文件选择器。
 */
interface ScrcpySettingsPort {
    /** 读取配置：全局字段与按设备字段一并返回。 */
    fun load(deviceUuid: String?): ScrcpySettings

    /** 保存配置：全局字段与按设备字段一并写入。 */
    fun save(
        deviceUuid: String?,
        settings: ScrcpySettings,
    )

    /** 弹出文件选择器选择 server jar；用户取消或平台无选择器时回调 null。 */
    fun pickServerJar(onPicked: (String?) -> Unit) = onPicked(null)

    /** 平台是否使用外部 scrcpy 可执行文件；false 表示内置实现。 */
    fun usesExternalExecutable(): Boolean = false

    /** 已配置的 scrcpy 可执行文件路径；无此概念的平台返回空串。 */
    fun scrcpyExecutablePath(): String = ""

    /** 保存 scrcpy 可执行文件路径；无此概念的平台不动作。 */
    fun setScrcpyExecutablePath(path: String) = Unit

    /** 已配置的 adb 可执行文件路径；使用内置 adb 的平台返回空串。 */
    fun adbExecutablePath(): String = ""

    /** 保存 adb 可执行文件路径；无此概念的平台不动作。 */
    fun setAdbExecutablePath(path: String) = Unit

    /** 弹出文件选择器选择 scrcpy 可执行文件；取消或平台无选择器时回调 null。 */
    fun pickScrcpyExecutable(onPicked: (String?) -> Unit) = onPicked(null)

    /** 弹出文件选择器选择 adb 可执行文件；取消或平台无选择器时回调 null。 */
    fun pickAdbExecutable(onPicked: (String?) -> Unit) = onPicked(null)
}

/** 由宿主提供实现。 */
val LocalScrcpySettingsPort = staticCompositionLocalOf<ScrcpySettingsPort?> { null }
