package notifyrelay.desktop.platform

import notifyrelay.data.config.ScrcpySettings
import notifyrelay.data.config.ScrcpySettingsStore
import notifyrelay.shared.ui.port.ScrcpySettingsPort
import javax.swing.SwingUtilities

/**
 * 桌面端 scrcpy 配置端口。
 *
 * 配置读写委托 [ScrcpySettingsStore]；工具路径由 [DesktopScrcpyLauncher] 维护，
 * 文件选择经 Swing 的 COM 文件对话框完成。
 */
internal object DesktopScrcpySettingsPort : ScrcpySettingsPort {
    override fun load(deviceUuid: String?): ScrcpySettings = ScrcpySettingsStore.load(deviceUuid)

    override fun save(
        deviceUuid: String?,
        settings: ScrcpySettings,
    ) = ScrcpySettingsStore.save(deviceUuid, settings)

    override fun usesExternalExecutable(): Boolean = true

    override fun scrcpyExecutablePath(): String = DesktopScrcpyLauncher.scrcpyPath()

    override fun setScrcpyExecutablePath(path: String) = DesktopScrcpyLauncher.setScrcpyPath(path)

    override fun adbExecutablePath(): String = DesktopScrcpyLauncher.adbPath()

    override fun setAdbExecutablePath(path: String) = DesktopScrcpyLauncher.setAdbPath(path)

    override fun pickScrcpyExecutable(onPicked: (String?) -> Unit) {
        var picked: String? = null
        val task =
            Runnable {
                picked = ComFileOpenDialog.open("选择 scrcpy 可执行文件", initialPath = DesktopScrcpyLauncher.scrcpyPath())
            }
        if (SwingUtilities.isEventDispatchThread()) task.run() else SwingUtilities.invokeAndWait(task)
        picked?.let {
            DesktopScrcpyLauncher.setScrcpyPath(it)
            DesktopToastHost.show("已设置 scrcpy 路径", DesktopToastHost.Duration.SHORT)
        }
        onPicked(picked)
    }
}
