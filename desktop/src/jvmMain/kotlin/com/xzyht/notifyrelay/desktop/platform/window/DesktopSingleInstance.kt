package com.xzyht.notifyrelay.desktop.platform.window

import com.xzyht.notifyrelay.base.log.Logger
import dev.nucleusframework.core.runtime.SingleInstanceManager
import java.nio.file.Path

/**
 * 桌面端单实例守卫。
 *
 * 使用 Nucleus core-runtime 的 [SingleInstanceManager]：首个实例持有锁文件；
 * 后续实例写恢复请求文件后退出，主实例收到请求后显示窗口。
 *
 * 共享路径随恢复请求一起转交：Nucleus 先把内容写进临时文件，再移动到恢复请求文件
 * 并通知主实例，主实例读完由 Nucleus 删除该文件，因此不需要另建交接目录。
 */
object DesktopSingleInstance {
    private const val TAG = "DesktopSingle"

    /** 锁标识：与打包后的应用目录区分开，避免与其它程序共用锁 */
    private const val LOCK_IDENTIFIER = "notifyrelay.desktop"

    /** 主实例收到二次启动请求时回调；参数为随请求转交的共享路径。 */
    @Volatile
    var onActivate: ((List<String>) -> Unit)? = null

    /**
     * 取得单实例所有权。
     *
     * @param sharedPaths 本次进程收到的共享路径；非首个实例时随恢复请求转交给主实例
     * @return true 表示本进程是首个实例；false 表示已有实例在运行且已收到请求
     */
    fun acquire(sharedPaths: List<String> = emptyList()): Boolean {
        SingleInstanceManager.configuration =
            SingleInstanceManager.Configuration(lockIdentifier = LOCK_IDENTIFIER)
        return SingleInstanceManager.isSingleInstance(
            onRestoreFileCreated = { writeSharedPaths(sharedPaths) },
            onRestoreRequest = {
                // 恢复请求的处理与删除都发生在本回调之后，文件内容此刻仍可读
                onActivate?.invoke(readSharedPaths())
            },
        )
    }

    /** 把一批共享路径写进恢复请求文件；无内容时留空，只表达「唤醒主实例」。 */
    private fun Path.writeSharedPaths(paths: List<String>) {
        if (paths.isEmpty()) return
        runCatching { toFile().writeText(paths.joinToString("\n")) }
            .onFailure { Logger.w(TAG, "写恢复请求内容失败", it) }
    }

    /** 读取恢复请求文件里的共享路径；文件缺失或不可读时为空列表。 */
    private fun Path.readSharedPaths(): List<String> {
        val text =
            runCatching { toFile().readText() }
                .onFailure { Logger.w(TAG, "读取恢复请求内容失败", it) }
                .getOrDefault("")
        val paths = text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        if (paths.isNotEmpty()) Logger.i(TAG, "收到 " + paths.size + " 个共享路径")
        return paths
    }
}
