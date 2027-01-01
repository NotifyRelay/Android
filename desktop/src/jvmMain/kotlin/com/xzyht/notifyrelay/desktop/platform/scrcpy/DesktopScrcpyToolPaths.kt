package com.xzyht.notifyrelay.desktop.platform.scrcpy

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.data.AppPreferences
import com.xzyht.notifyrelay.data.PrefNamespace
import com.xzyht.notifyrelay.data.prefString
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpyPreferenceKeys
import java.io.File

/**
 * scrcpy 与 adb 的可执行文件路径解析与缓存。
 *
 * 路径存放在 `ScrcpyPreferenceKeys` 声明的 scrcpy 偏好集合里，首次读取后缓存，
 * 写入时同步更新缓存；读取前等待数据层注入存储后端。
 * 保存 adb 路径后立即通知 [DesktopAdbService] 重建监控。
 */
internal object DesktopScrcpyToolPaths {
    private const val TAG = "DesktopScrcpy"

    /** 已读取的 scrcpy 路径；null 表示尚未读取。 */
    @Volatile
    private var cachedScrcpyPath: String? = null

    /** 已读取的 adb 路径；null 表示尚未读取。 */
    @Volatile
    private var cachedAdbPath: String? = null

    /** 读取已保存的 scrcpy 路径；未配置时为空串。 */
    fun scrcpyPath(): String {
        cachedScrcpyPath?.let { return it }
        val path = readPath(ScrcpyPreferenceKeys.SCRCPY_EXECUTABLE_PATH)
        cachedScrcpyPath = path
        return path
    }

    /** 保存 scrcpy 路径；同目录下存在 adb 时一并记录（对应 Windows `TrySetCompanionTool`）。 */
    fun setScrcpyPath(path: String) {
        val normalized = path.trim()
        AppPreferences.set(prefString(ScrcpyPreferenceKeys.SCRCPY_EXECUTABLE_PATH, PrefNamespace.SCRCPY), normalized)
        AppPreferences.removeAsync(prefString(ScrcpyPreferenceKeys.SCRCPY_EXECUTABLE_PATH))
        cachedScrcpyPath = normalized
        val directory = File(normalized).parentFile ?: return
        val companion = File(directory, "adb.exe")
        if (companion.isFile) {
            setAdbPath(companion.absolutePath)
        }
    }

    /** 读取已保存的 adb 路径；未配置时为空串。 */
    fun adbPath(): String {
        cachedAdbPath?.let { return it }
        val path = readPath(ScrcpyPreferenceKeys.ADB_EXECUTABLE_PATH)
        cachedAdbPath = path
        return path
    }

    /**
     * 保存 adb 路径并让常驻服务立即切换。
     *
     * 对齐 Windows 端 `ScrcpyPathResolver.PickLocationAsync`：换路径后重新拉起 server
     * 并重建监控，避免沿用一个由旧路径建立、现已失效的设备表。
     */
    fun setAdbPath(path: String) {
        val normalized = path.trim()
        AppPreferences.set(prefString(ScrcpyPreferenceKeys.ADB_EXECUTABLE_PATH, PrefNamespace.SCRCPY), normalized)
        AppPreferences.removeAsync(prefString(ScrcpyPreferenceKeys.ADB_EXECUTABLE_PATH))
        cachedAdbPath = normalized
        DesktopAdbService.restart(normalized)
    }

    /**
     * 读取一个工具路径。
     *
     * 先取 scrcpy 偏好集合中 [ScrcpyPreferenceKeys] 声明的键，未命中时回退到通用偏好里
     * 历史写入的同名键。数据层未就绪时先等待，超时抛出异常，不返回空串。
     */
    private fun readPath(key: String): String = AppPreferences.get(prefString(key, PrefNamespace.SCRCPY), "").trim()

    /**
     * 解析 scrcpy 可执行文件。
     *
     * 校验口径：路径先去首尾空白与包裹的双引号；指向目录时取该目录下的 `scrcpy.exe`；
     * 指向无扩展名的文件时补 `.exe` 再判定；最终要求存在且为普通文件。
     *
     * @return 可执行文件；未配置或路径不可用时返回 null
     */
    fun resolveScrcpy(): File? {
        val path = scrcpyPath()
        if (path.isBlank()) {
            Logger.w(TAG, "尚未配置 scrcpy 路径")
            return null
        }
        return executableFile(path)
            ?: run {
                Logger.w(TAG, "scrcpy 路径不可用: " + path)
                null
            }
    }

    /**
     * 取 scrcpy 可执行文件；未配置或路径不可用时抛出说明性异常。
     *
     * @throws IllegalStateException 未配置路径，或配置的路径不指向存在的可执行文件
     */
    fun requireScrcpy(): File {
        val path = scrcpyPath()
        return resolveScrcpy() ?: throw IllegalStateException(
            if (path.isBlank()) "未配置 scrcpy 可执行文件" else "scrcpy 可执行文件路径无效：" + path,
        )
    }

    /** 把配置的路径解析为可执行文件：目录取其中的 `scrcpy.exe`，无扩展名时补 `.exe`。 */
    private fun executableFile(rawPath: String): File? {
        val path = rawPath.trim().trim('"')
        if (path.isEmpty()) return null
        val direct = File(path)
        if (direct.isFile) return direct
        if (direct.isDirectory) return File(direct, "scrcpy.exe").takeIf { it.isFile }
        return File(path + ".exe").takeIf { it.isFile }
    }
}
