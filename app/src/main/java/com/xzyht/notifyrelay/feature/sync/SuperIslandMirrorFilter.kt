package com.xzyht.notifyrelay.feature.sync

import com.xzyht.notifyrelay.base.config.FilterConfigDefaults
import com.xzyht.notifyrelay.data.config.SuperIslandConfigPolicy
import com.xzyht.notifyrelay.data.database.repository.DatabaseRepository
import com.xzyht.notifyrelay.feature.notification.superisland.store.LocalSuperIslandTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

/**
 * 超级岛入站镜像过滤判定。
 *
 * 镜像过滤开启时，本机正在活跃展示同一映射包名的非结束包视为对称镜像回声，应跳过远程复刻。
 * 表中无记录时默认包名视为启用，其余视为关闭。
 */
internal object SuperIslandMirrorFilter {
    private val DEFAULT_MIRROR_PACKAGES: List<String>
        get() = FilterConfigDefaults.defaultMirrorPackages

    fun shouldSkip(
        mappedPkg: String,
        isEnd: Boolean,
    ): Boolean {
        if (!SuperIslandConfigPolicy.isMirrorFilterEnabled()) return false
        val isMirrorEnabled =
            runBlocking(Dispatchers.IO) {
                val dao = DatabaseRepository.getInstance().superIslandMirrorFilterDao
                val all = dao.getAllPackages()
                val entry = all.find { it.packageName == mappedPkg }
                when {
                    entry != null -> entry.enabled
                    // 默认包名：表中未初始化行时默认启用（与旧 disabled_defaults 语义一致）
                    DEFAULT_MIRROR_PACKAGES.contains(mappedPkg) -> true
                    else -> false
                }
            }
        return isMirrorEnabled && LocalSuperIslandTracker.isActive(mappedPkg) && !isEnd
    }
}
