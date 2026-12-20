package com.xzyht.notifyrelay.desktop.platform.file

import com.xzyht.notifyrelay.base.log.Logger

/**
 * 共享目标激活参数。
 *
 * 共享面板激活的是 MSIX 清单声明的 `app/resources/notifyrelay-share-entry.exe`：
 * 只有被系统激活的那个进程持有 WinRT 激活上下文，而 jpackage 启动器会用 CreateProcess
 * 再起一个 JVM 子进程，子进程读不到该上下文。入口程序读取共享内容后以
 * `--share-path <路径>` 拉起主程序，每个路径一个标记参数。
 *
 * 文件用其原始路径；文本、链接与位图由入口程序写进系统临时目录后同样以路径给出。
 */
object DesktopShareActivation {
    private const val TAG = "DesktopShareActivation"

    /** 共享路径参数标记；与入口程序的 `SHARE_PATH_ARG` 一致。 */
    private const val SHARE_PATH_ARG = "--share-path"

    /**
     * 从启动参数取出共享路径。
     *
     * 标记后的参数视为路径；标记缺失或其后没有值时不产生条目。
     *
     * @param args 主程序的启动参数
     * @return 共享路径；非共享启动时为空列表
     */
    fun pathsOf(args: Array<String>): List<String> {
        val paths = mutableListOf<String>()
        var index = 0
        while (index < args.size) {
            if (args[index] == SHARE_PATH_ARG) {
                args.getOrNull(index + 1)?.takeIf { it.isNotBlank() }?.let(paths::add)
                index += 2
            } else {
                index++
            }
        }
        if (paths.isNotEmpty()) Logger.i(TAG, "收到 " + paths.size + " 个共享路径")
        return paths
    }
}
