package com.xzyht.notifyrelay.desktop.platform.clipboard

import com.sun.jna.Library
import com.sun.jna.Native
import com.xzyht.notifyrelay.base.log.Logger

/**
 * 当前系统是否为 Windows。
 *
 * 桌面端多处能力（原生库加载、HWND 取句柄、COM 文件对话框）只在 Windows 成立，
 * 判断口径统一在这里。
 */
internal fun isWindows(): Boolean = System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)

/**
 * 按需加载一个 Windows 系统库。
 *
 * @param name 系统库名（如 `user32`），大小写须与系统一致。
 * @param tag 日志标签，使用调用方自己的 TAG。
 * @param what 加载失败时描述的能力名，用于日志。
 * @returns 库接口实例；非 Windows 或加载失败时为 null。
 */
internal inline fun <reified T : Library> loadWin32Library(
    name: String,
    tag: String,
    what: String,
): Lazy<T?> =
    lazy {
        if (!isWindows()) return@lazy null
        runCatching { Native.load(name, T::class.java) }
            .onFailure { Logger.w(tag, "加载 " + name + " 失败，" + what + "不可用", it) }
            .getOrNull()
    }
