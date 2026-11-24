package com.xzyht.notifyrelay.feature.platform

import android.content.Context
import com.xzyht.notifyrelay.feature.appslist.InstalledAppsRepository
import notifyrelay.base.util.AppListHelper
import notifyrelay.base.util.DeviceUtils
import notifyrelay.base.util.PermissionHelper
import notifyrelay.domain.feature.appslist.AppLabelPort
import notifyrelay.domain.feature.appslist.InstalledPackagesPort
import notifyrelay.domain.platform.FormFactorPort

/** 设备形态端口：平板判定与系统版本均取 Android 系统能力。 */
class AndroidFormFactorPort(
    private val context: Context,
) : FormFactorPort {
    override fun isTablet(): Boolean = DeviceUtils.isTablet(context)

    override fun osVersion(): String? = PermissionHelper.getDetailedOsVersion()
}

/** 已安装应用包名端口：以 [InstalledAppsRepository] 为唯一来源。 */
class AndroidInstalledPackagesPort(
    private val context: Context,
) : InstalledPackagesPort {
    override suspend fun installedPackages(): Set<String> = InstalledAppsRepository.getInstalledPackageNames(context)

    override fun installedPackagesSync(): Set<String> = InstalledAppsRepository.getInstalledPackageNamesSync(context)
}

/**
 * 本机应用显示名端口：经包管理器取应用名，失败回落包名。
 *
 * 只缓存查询成功的结果：通知监听热路径每条通知都会取一次标签，而包名与应用名在进程
 * 生命周期内不变。失败回落值（包名本身）不缓存——包管理器瞬时失败或应用标签尚未就绪时
 * 缓存它会让该包名永远取不到真实应用名。
 */
class AndroidAppLabelPort(
    private val context: Context,
) : AppLabelPort {
    private val labels = mutableMapOf<String, String>()

    override fun labelOf(packageName: String): String {
        synchronized(labels) { labels[packageName] }?.let { return it }
        val label = runCatching { AppListHelper.getApplicationLabel(context, packageName) }.getOrNull()
        if (label.isNullOrEmpty()) return packageName
        synchronized(labels) { labels[packageName] = label }
        return label
    }
}
