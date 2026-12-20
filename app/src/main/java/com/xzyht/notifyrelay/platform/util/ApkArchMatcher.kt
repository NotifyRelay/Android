package com.xzyht.notifyrelay.platform.util

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/** 读取 Android 已安装应用与设备的 ABI；资产匹配规则位于 :checkupdata 的 AssetSpec。 */
object ApkArchMatcher {
    fun getDeviceAbi(): String = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"

    fun getInstalledAppAbi(context: Context): String? =
        try {
            val appInfo =
                context.packageManager.getApplicationInfo(
                    context.packageName,
                    PackageManager.GET_SHARED_LIBRARY_FILES,
                )

            val nativeLibraryDir = appInfo.nativeLibraryDir
            when {
                nativeLibraryDir.contains("arm64") -> "arm64-v8a"
                nativeLibraryDir.contains("armeabi") || nativeLibraryDir.contains("arm") -> "armeabi-v7a"
                nativeLibraryDir.contains("x86_64") || nativeLibraryDir.contains("x64") -> "x86_64"
                nativeLibraryDir.contains("x86") || nativeLibraryDir.contains("i386") -> "x86"
                else -> null
            }
        } catch (_: Exception) {
            null
        }

    fun getInstalledAppAbiOrDevice(context: Context): String = getInstalledAppAbi(context) ?: getDeviceAbi()

    /** 设备 ABI 优先级：已安装应用的 ABI 在最前，其余按设备声明顺序去重。 */
    fun supportedAbis(context: Context): List<String> {
        val installed = getInstalledAppAbiOrDevice(context)
        return (listOf(installed) + Build.SUPPORTED_ABIS.toList()).distinct()
    }
}
