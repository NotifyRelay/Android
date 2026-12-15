package com.xzyht.notifyrelay.desktop.platform.scrcpy

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.data.config.ScrcpySettingsStore
import com.xzyht.notifyrelay.desktop.platform.file.ComFileOpenDialog
import com.xzyht.notifyrelay.desktop.platform.window.DesktopToastHost
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpySettings
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.ScrcpySettingsPort
import java.util.concurrent.atomic.AtomicBoolean
import javax.swing.SwingUtilities

/**
 * 桌面端 scrcpy 配置端口。
 *
 * 配置读写委托 [ScrcpySettingsStore]；工具路径由 [DesktopScrcpyToolPaths] 维护，
 * 文件选择经 Swing 的 COM 文件对话框完成。
 */
internal object DesktopScrcpySettingsPort : ScrcpySettingsPort {
    override fun load(deviceUuid: String?): ScrcpySettings {
        Logger
            .i("DesktopScrcpySettings", "load 开始, thread=" + Thread.currentThread().name + ", uuid=" + deviceUuid)
        val value = ScrcpySettingsStore.load(deviceUuid)
        Logger
            .i("DesktopScrcpySettings", "load 完成")
        return value
    }

    override fun save(
        deviceUuid: String?,
        settings: ScrcpySettings,
    ) = ScrcpySettingsStore.save(deviceUuid, settings)

    override fun usesExternalExecutable(): Boolean = true

    override fun scrcpyExecutablePath(): String {
        Logger
            .i("DesktopScrcpySettings", "scrcpyExecutablePath 开始, thread=" + Thread.currentThread().name)
        val value = DesktopScrcpyToolPaths.scrcpyPath()
        Logger
            .i("DesktopScrcpySettings", "scrcpyExecutablePath 完成: " + value)
        return value
    }

    override fun setScrcpyExecutablePath(path: String) = DesktopScrcpyToolPaths.setScrcpyPath(path)

    override fun adbExecutablePath(): String {
        Logger
            .i("DesktopScrcpySettings", "adbExecutablePath 开始, thread=" + Thread.currentThread().name)
        val value = DesktopScrcpyToolPaths.adbPath()
        Logger
            .i("DesktopScrcpySettings", "adbExecutablePath 完成: " + value)
        return value
    }

    override fun setAdbExecutablePath(path: String) = DesktopScrcpyToolPaths.setAdbPath(path)

    override fun pickScrcpyExecutable(onPicked: (String?) -> Unit) {
        chooseFile("选择 scrcpy 可执行文件", DesktopScrcpyToolPaths.scrcpyPath()) { picked ->
            picked?.let {
                DesktopScrcpyToolPaths.setScrcpyPath(it)
                DesktopToastHost.show("已设置 scrcpy 路径", DesktopToastHost.Duration.SHORT)
            }
            onPicked(picked)
        }
    }

    override fun pickAdbExecutable(onPicked: (String?) -> Unit) {
        chooseFile("选择 adb 可执行文件", DesktopScrcpyToolPaths.adbPath()) { picked ->
            picked?.let {
                DesktopScrcpyToolPaths.setAdbPath(it)
                DesktopToastHost.show("已设置 adb 路径", DesktopToastHost.Duration.SHORT)
            }
            onPicked(picked)
        }
    }

    /**
     * 弹出文件选择对话框，回调在对话框关闭后于 Swing 事件线程执行。
     *
     * 对话框打开期间再次调用直接忽略：对话框是模态的，重复投递只会堆出更多窗口。
     */
    private fun chooseFile(
        title: String,
        initialPath: String,
        onDone: (String?) -> Unit,
    ) {
        if (!dialogOpen.compareAndSet(false, true)) return
        SwingUtilities.invokeLater {
            val picked =
                try {
                    ComFileOpenDialog.open(title, initialPath = initialPath)
                } finally {
                    dialogOpen.set(false)
                }
            onDone(picked)
        }
    }

    /** 是否有文件选择对话框正在显示。 */
    private val dialogOpen =
        AtomicBoolean(false)
}
