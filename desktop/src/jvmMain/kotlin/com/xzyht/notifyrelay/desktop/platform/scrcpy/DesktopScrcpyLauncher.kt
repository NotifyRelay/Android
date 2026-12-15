package com.xzyht.notifyrelay.desktop.platform.scrcpy

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.data.config.ScrcpySettingsStore
import com.xzyht.notifyrelay.desktop.platform.window.DesktopToastHost
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpyOptions
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpySettings
import java.io.IOException

/**
 * 桌面端 scrcpy 启动编排。
 *
 * 负责解析投屏或仅音频启动所需的 adb 序列号、按设备配置决定是否先解锁，再把命令行交给
 * [DesktopScrcpyProcessRegistry] 登记与监视。工具路径由 [DesktopScrcpyToolPaths] 解析与缓存，
 * 启动前解锁与密码缓存由 [DesktopScrcpyUnlocker] 承担。
 *
 * 启动失败时向用户提示并返回 false；序列号解析不到或 scrcpy 路径不可用时不会启动进程。
 */
object DesktopScrcpyLauncher {
    private const val TAG = "DesktopScrcpy"

    /**
     * 启动指定设备的投屏。
     *
     * 序列号由 adb 实测得出（AndroidId / 型号匹配 → 偏好选择 → 必要时自动重连），
     * 不再假定 ip:5555。
     *
     * @param deviceUuid 设备 UUID（用于读取该设备的配置）
     * @param deviceName 设备显示名（型号模糊匹配用）
     * @param deviceIp 设备 IP（自动重连与无线连接用）
     * @param startApp 启动后拉起的包名；为空表示仅投屏
     * @param startAppTitle 启动应用时的窗口标题；为空则用包名
     * @return 是否成功启动
     */
    fun launch(
        deviceUuid: String,
        deviceName: String,
        deviceIp: String,
        startApp: String = "",
        startAppTitle: String = "",
    ): Boolean {
        val executable = DesktopScrcpyToolPaths.resolveScrcpy()
        if (executable == null) {
            DesktopToastHost.show("未找到 scrcpy，请先在屏幕镜像设置中选择路径", DesktopToastHost.Duration.LONG)
            return false
        }
        val settings = ScrcpySettingsStore.load(deviceUuid)

        // 解析实际可用的 adb 序列号；失败时不再退化为固定端口
        val serial = resolveSerialWith(deviceUuid, deviceName, deviceIp, settings)
        if (serial.isNullOrBlank()) {
            DesktopToastHost.show("未找到该设备的 adb 连接，请确认已开启 USB 调试或无线调试", DesktopToastHost.Duration.LONG)
            return false
        }
        // 同一设备重复启动：先终止已有进程（对应 Windows 端 killExistingProcess）
        DesktopScrcpyProcessRegistry.stop(serial)

        // 启动前按设备配置解锁（对齐 Windows ScrcpyDeviceSelector.ResolveDeviceSerialAsync）
        if (settings.unlockBeforeLaunch) {
            DesktopScrcpyUnlocker.unlockIfNeeded(DesktopScrcpyToolPaths.adbPath(), deviceUuid, serial, settings)
        }

        val args = ScrcpyOptions.buildArguments(settings, serial, startApp, startAppTitle)
        return try {
            val command = listOf(executable.absolutePath) + args
            Logger.i(TAG, "启动 scrcpy: " + command.joinToString(" "))
            // 不合并 stderr：错误输出单独回收，异常退出时用于提示与日志
            DesktopScrcpyProcessRegistry.launch(command, deviceUuid, serial)
            true
        } catch (e: IOException) {
            Logger.e(TAG, "启动 scrcpy 失败: " + serial, e)
            DesktopToastHost.show("启动投屏失败：" + (e.message ?: ""), DesktopToastHost.Duration.LONG)
            false
        }
    }

    /**
     * 以仅音频模式启动 scrcpy（`--no-video`），把设备声音转发到本机播放。
     *
     * 与 [launch] 共用序列号解析与解锁流程，仅参数固定为音频转发集合；
     * 进程同样按序列号登记，退出由进程监视器回收。
     *
     * @param audioOnly 为 true 时强制仅音频（忽略设备投屏配置）
     * @return 是否成功启动
     */
    fun launchAudio(
        deviceUuid: String,
        deviceName: String,
        deviceIp: String,
        audioOnly: Boolean = true,
    ): Boolean {
        val executable = DesktopScrcpyToolPaths.resolveScrcpy()
        if (executable == null) {
            DesktopToastHost.show("未找到 scrcpy，请先在屏幕镜像设置中选择路径", DesktopToastHost.Duration.LONG)
            return false
        }
        val settings = ScrcpySettingsStore.load(deviceUuid)
        val serial = resolveSerialWith(deviceUuid, deviceName, deviceIp, settings)
        if (serial.isNullOrBlank()) {
            DesktopToastHost.show("未找到该设备的 adb 连接，无法转发音频", DesktopToastHost.Duration.LONG)
            return false
        }
        if (settings.unlockBeforeLaunch) {
            DesktopScrcpyUnlocker.unlockIfNeeded(DesktopScrcpyToolPaths.adbPath(), deviceUuid, serial, settings)
        }

        // 仅音频模式：强制 --no-video，其余音频参数沿用设备配置
        val args =
            ScrcpyOptions.buildArguments(
                settings.copy(noVideo = audioOnly || settings.noVideo),
                serial,
            )
        return try {
            val command = listOf(executable.absolutePath) + args
            Logger.i(TAG, "启动 scrcpy 音频转发: " + command.joinToString(" "))
            DesktopScrcpyProcessRegistry.launch(command, deviceUuid, serial)
            true
        } catch (e: IOException) {
            Logger.e(TAG, "启动 scrcpy 音频转发失败: " + serial, e)
            DesktopToastHost.show("启动音频转发失败：" + (e.message ?: ""), DesktopToastHost.Duration.LONG)
            false
        }
    }

    /** 解析指定设备当前可用的 adb 序列号；无连接时返回 null。 */
    fun resolveSerialFor(
        deviceUuid: String,
        deviceName: String,
        deviceIp: String,
    ): String? = resolveSerialWith(deviceUuid, deviceName, deviceIp, ScrcpySettingsStore.load(deviceUuid))

    /**
     * 以已加载的设置解析设备当前可用的 adb 序列号。
     *
     * @param deviceUuid 设备 UUID。
     * @param deviceName 设备名。
     * @param deviceIp 设备 IP。
     * @param settings 该设备的 scrcpy 设置。
     * @returns adb 序列号；无连接时返回 null。
     */
    fun resolveSerialWith(
        deviceUuid: String,
        deviceName: String,
        deviceIp: String,
        settings: ScrcpySettings,
    ): String? =
        DesktopAdbDeviceResolver.resolveSerial(
            adbPath = DesktopScrcpyToolPaths.adbPath(),
            deviceUuid = deviceUuid,
            deviceName = deviceName,
            deviceIp = deviceIp,
            preference = settings.devicePreference,
            tcpipEnabled = settings.adbTcpipModeEnabled,
        )

    /** 按设备 UUID 停止该设备的 scrcpy 进程（投屏与音频共用一张进程表）。 */
    fun stopByDeviceUuid(
        deviceUuid: String,
        deviceName: String,
        deviceIp: String,
    ) {
        // 先用当前解析结果停止；解析不到时回落到按 IP 推导的常见序列号
        val serial = resolveSerialFor(deviceUuid, deviceName, deviceIp)
        if (serial != null) {
            DesktopScrcpyProcessRegistry.stop(serial)
        }
        DesktopScrcpyProcessRegistry.takeSerials(deviceUuid).forEach { DesktopScrcpyProcessRegistry.stop(it) }
    }
}
