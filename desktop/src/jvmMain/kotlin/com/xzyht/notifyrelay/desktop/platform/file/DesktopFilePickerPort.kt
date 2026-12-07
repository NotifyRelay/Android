package com.xzyht.notifyrelay.desktop.platform.file

import com.xzyht.notifyrelay.desktop.DataLayerDesktop
import com.xzyht.notifyrelay.shared.platform.port.file.FilePickerPort
import javax.swing.SwingUtilities

/**
 * 桌面端文件选取。
 *
 * 用现代 COM 文件对话框（[ComFileOpenDialog]）多选，选中路径直接交给文件通道：
 * 与窗口拖放、共享面板走同一条待发送批次与目标选择。
 *
 * 对话框要求 STA，必须投递到 Swing 事件线程执行。
 *
 * @param showWindow 把主窗口带到前台；窗口隐藏在托盘时，目标选择弹窗否则不可见
 */
internal class DesktopFilePickerPort(
    private val showWindow: () -> Unit,
) : FilePickerPort {
    override fun pickFilesToShare() {
        val task =
            Runnable {
                val paths = ComFileOpenDialog.openMultiple("选择要发送的文件")
                if (paths.isEmpty()) return@Runnable
                showWindow()
                DataLayerDesktop.fileShare
                    ?.sharePaths(paths)
            }
        if (SwingUtilities.isEventDispatchThread()) {
            task.run()
        } else {
            SwingUtilities.invokeLater(task)
        }
    }
}
