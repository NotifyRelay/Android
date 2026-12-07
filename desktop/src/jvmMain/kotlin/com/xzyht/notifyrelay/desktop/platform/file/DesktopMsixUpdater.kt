package com.xzyht.notifyrelay.desktop.platform.file

import com.xzyht.notifyrelay.base.log.Logger
import java.io.File

/**
 * MSIX 包安装。
 *
 * 与 `gradlew :desktop:deployMsix` 同一顺序：停进程 → 卸载同标识旧包 → 安装新包。
 * 同标识同版本的包会被 `Add-AppxPackage` 拒绝，因此必须先卸载。
 *
 * 安装由独立的 PowerShell 进程完成：本进程占用着应用镜像里的原生库，由它卸载会失败，
 * 故脚本先等本进程退出，调用方随即退出应用。
 */
object DesktopMsixUpdater {
    private const val TAG = "MsixUpdater"

    /** 包标识名，与清单的 Identity/Name 一致。 */
    private const val PACKAGE_NAME = "NotifyRelay.Desktop"

    /** 更新缓存的根目录，与构造 `CheckUpdateManager` 时传入的目录一致。 */
    fun cacheRoot(): File = File(System.getProperty("user.home"), ".notifyrelay/cache")

    /**
     * 下载器落盘的文件：缓存根目录下的 `downloads` 目录。
     *
     * @param fileName 发行资产文件名
     */
    fun downloadedFile(fileName: String): File = File(File(cacheRoot(), "downloads"), fileName)

    /**
     * 拉起安装脚本。
     *
     * 调用方在返回 true 后必须退出应用：脚本先等本进程退出，再卸载旧包、安装新包。
     *
     * @param msix 已下载的 MSIX 文件
     * @return 安装脚本是否成功拉起
     */
    fun install(msix: File): Boolean {
        if (!msix.isFile) {
            Logger.w(TAG, "MSIX 文件不存在: " + msix.absolutePath)
            return false
        }
        return runCatching {
            ProcessBuilder(
                "powershell",
                "-NoProfile",
                "-WindowStyle",
                "Hidden",
                "-Command",
                installScript(msix),
            ).start()
            Logger.i(TAG, "安装脚本已拉起，应用随即退出")
            true
        }.onFailure { Logger.e(TAG, "拉起安装脚本失败", it) }
            .getOrDefault(false)
    }

    /**
     * 安装脚本。
     *
     * 只使用不带 PowerShell 变量的管道与按名等待：Kotlin 字符串里的字面美元符号需要转义，
     * 避开变量后脚本可以直接内联。
     *
     * @param msix 目标 MSIX
     */
    private fun installScript(msix: File): String {
        val path = msix.absolutePath.replace("'", "''")
        return listOf(
            "\$ErrorActionPreference = 'Stop'",
            // 等本进程退出：卸载与安装都需要释放应用镜像里的原生库
            "Wait-Process -Name 'NotifyRelay' -ErrorAction SilentlyContinue",
            "Start-Sleep -Milliseconds 800",
            "Get-AppxPackage -Name '$PACKAGE_NAME' -ErrorAction SilentlyContinue | Remove-AppxPackage -ErrorAction SilentlyContinue",
            // 卸载是异步完成的，紧接着安装会撞上「正在更新」错误
            "Start-Sleep -Milliseconds 1200",
            "Add-AppxPackage -Path '$path'",
        ).joinToString(";\n")
    }
}
