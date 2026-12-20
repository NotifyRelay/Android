package com.xzyht.notifyrelay.desktop.platform.scrcpy

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.desktop.platform.window.DesktopToastHost
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet

/**
 * scrcpy 外部进程的运行表、设备序列号登记与退出监视。
 *
 * 每台设备最多一个进程，按 adb 序列号索引；进程退出码 0 / 2 / -1 视为正常结束
 * （2 与 -1 是 scrcpy 在设备断开时的既有取值），其余上报提示。
 * 进程的 stdin/stdout/stderr 由监视线程并发回收，stderr 用于异常退出时上报。
 */
internal object DesktopScrcpyProcessRegistry {
    private const val TAG = "DesktopScrcpy"

    /** scrcpy 图标环境变量：由宿主导出后 scrcpy 用作窗口图标。 */
    private const val ENV_ICON_PATH = "SCRCPY_ICON_PATH"

    /** 正在运行的进程：设备序列号 → 进程。 */
    private val runningProcesses = ConcurrentHashMap<String, Process>()

    /** 该设备既有进程的序列号登记：UUID → 序列号。 */
    private val deviceSerials = ConcurrentHashMap<String, MutableSet<String>>()

    /**
     * 启动进程并登记到运行表，随后交给进程监视器。
     *
     * @param command 命令行。
     * @param deviceUuid 设备 UUID。
     * @param serial 该设备当前使用的 adb 序列号。
     * @returns 启动的进程。
     */
    fun launch(
        command: List<String>,
        deviceUuid: String,
        serial: String,
    ): Process {
        val builder = ProcessBuilder(command).redirectErrorStream(false)
        windowIconPath()?.let { builder.environment()[ENV_ICON_PATH] = it }
        val process = builder.start()
        runningProcesses[serial] = process
        rememberSerial(deviceUuid, serial)
        watchProcess(serial, process)
        return process
    }

    /** 记录设备与序列号的对应关系，供按设备停止时精确命中。 */
    private fun rememberSerial(
        deviceUuid: String,
        serial: String,
    ) {
        deviceSerials.getOrPut(deviceUuid) { CopyOnWriteArraySet() }.add(serial)
    }

    /** 取该设备登记过的序列号集合并移除登记。 */
    fun takeSerials(deviceUuid: String): Set<String> {
        val serials = deviceSerials.remove(deviceUuid) ?: return emptySet()
        return serials.toSet()
    }

    /**
     * 该设备在当前进程中登记过的序列号。
     *
     * 只读：不改变登记表，供界面判断「本设备是否有投屏进程」。进程退出后登记项仍在，
     * 调用方需再按 [isRunning] 确认。
     *
     * @param deviceUuid 设备 UUID
     * @return 序列号集合；未登记过时为空集
     */
    fun registeredSerials(deviceUuid: String): Set<String> = deviceSerials[deviceUuid]?.toSet().orEmpty()

    /** 停止指定设备的投屏进程。 */
    fun stop(serial: String) {
        val process = runningProcesses.remove(serial) ?: return
        runCatching { process.destroy() }
            .onFailure { Logger.w(TAG, "终止 scrcpy 失败: " + serial, it) }
    }

    /** 指定设备是否正在投屏。 */
    fun isRunning(serial: String): Boolean {
        val process = runningProcesses[serial] ?: return false
        if (process.isAlive) return true
        runningProcesses.remove(serial)
        return false
    }

    /** 后台等待进程结束并按退出码给出反馈。 */
    private fun watchProcess(
        serial: String,
        process: Process,
    ) {
        Thread({
            // 并发回收两路输出，避免管道写满阻塞；stderr 用于异常退出时上报
            val errorBuffer = StringBuilder()
            val outThread =
                Thread({
                    runCatching {
                        process.inputStream.bufferedReader().forEachLine { line ->
                            if (line.isNotBlank()) Logger.d(TAG, "scrcpy: " + line)
                        }
                    }
                }, "scrcpy-out-" + serial).apply {
                    isDaemon = true
                    start()
                }
            val errThread =
                Thread({
                    runCatching {
                        process.errorStream.bufferedReader().forEachLine { line ->
                            if (line.isNotBlank()) {
                                synchronized(errorBuffer) { errorBuffer.appendLine(line) }
                            }
                        }
                    }
                }, "scrcpy-err-" + serial).apply {
                    isDaemon = true
                    start()
                }

            val code =
                runCatching { process.waitFor() }
                    .getOrDefault(-1)
            runCatching {
                outThread.join(1000)
                errThread.join(1000)
            }
            runningProcesses.remove(serial)
            // 0 正常结束；2 与 -1 为 scrcpy 在设备断开 / 被终止时的既有取值，不报错
            if (code != 0 && code != 2 && code != -1) {
                val detail = synchronized(errorBuffer) { errorBuffer.toString().trim() }
                Logger.w(TAG, "scrcpy 异常退出: serial=" + serial + " code=" + code + (if (detail.isEmpty()) "" else " 错误输出=" + detail))
                DesktopToastHost.show(
                    if (detail.isEmpty()) "投屏已退出（退出码 " + code + "）" else "投屏失败：" + detail.lineSequence().first(),
                    DesktopToastHost.Duration.LONG,
                )
            } else {
                Logger.i(TAG, "scrcpy 已结束: serial=" + serial + " code=" + code)
            }
        }, "scrcpy-watch-" + serial).apply {
            isDaemon = true
            start()
        }
    }

    /** 窗口图标路径：优先使用应用数据目录下导出好的图标文件。 */
    private fun windowIconPath(): String? {
        val file = File(System.getProperty("user.home"), ".notifyrelay/scrcpy_icon.png")
        return if (file.exists()) file.absolutePath else null
    }
}
