package com.xzyht.notifyrelay.feature.sync

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.util.PermissionHelper
import com.xzyht.notifyrelay.core.NativeCore
import java.util.concurrent.ConcurrentHashMap

/**
 * 超级岛入站锁屏去重登记表。
 *
 * 去重判定由 core 的 TTL 去重表执行；本地登记按来源聚合去重键，
 * 结束包按来源或特征后缀清理对应键。
 */
internal object SuperIslandLockScreenDedup {
    // 锁屏去重 TTL（毫秒）：同一远端岛在锁屏期间的重复包直接丢弃
    private const val SI_DEDUP_TTL_MS = 300_000L

    private val registeredDedupKeys = ConcurrentHashMap<String, MutableSet<String>>()

    /** 锁屏去重：命中返回 true（应丢弃）。 */
    fun isDuplicate(dedupKey: String): Boolean = NativeCore.isReady() && NativeCore.dedup(0, dedupKey, SI_DEDUP_TTL_MS) == 0

    /**
     * 锁屏包准入：缺失 featureId 时跳过去重直接准入；系统版本高于 OS3.0.200 时跳过去重；
     * 其余情况按 core 去重表判定，重复包返回 false，首次包登记后返回 true。
     */
    fun admitLocked(
        featureId: String,
        sourceKey: String,
        dedupKey: String,
        title: String?,
    ): Boolean {
        if (featureId.isBlank()) {
            // 缺失 featureId 时共享去重键会误伤同设备同应用的其他通知，跳过锁屏去重正常展示
            Logger.w("超级岛", "featureId 缺失，跳过锁屏去重: sourceKey=$sourceKey, title=${title ?: "无标题"}")
            return true
        }
        val osVersion = PermissionHelper.getDetailedOsVersion()
        val shouldSkipDedup = PermissionHelper.isVersionGreaterThan(osVersion, "OS3.0.200")
        if (shouldSkipDedup) {
            Logger.i("超级岛", "澎湃系统版本高于OS3.0.200，跳过锁屏去重: sourceKey=$sourceKey, title=${title ?: "无标题"}")
            return true
        }
        if (isDuplicate(dedupKey)) {
            Logger.i("超级岛", "锁屏重复通知去重: sourceKey=$sourceKey, title=${title ?: "无标题"}")
            return false
        }
        register(sourceKey, dedupKey)
        Logger.i("超级岛", "首次处理超级岛通知，添加到去重缓存: $dedupKey, title=${title ?: "无标题"}")
        return true
    }

    /** 登记已接受展示的去重键。 */
    fun register(
        sourceKey: String,
        dedupKey: String,
    ) {
        registeredDedupKeys.computeIfAbsent(sourceKey) { mutableSetOf() }.add(dedupKey)
    }

    /** 按来源清理去重登记。 */
    fun clearBySource(sourceKey: String) {
        registeredDedupKeys.remove(sourceKey)?.forEach { dedupClear(it) }
    }

    /** 按远端设备、映射包名与特征后缀清理去重登记。 */
    fun clearBySuffix(
        remoteUuid: String,
        mappedPkg: String,
        featureSuffix: String,
    ) {
        val matched =
            registeredDedupKeys.entries.filter {
                it.key.startsWith("$remoteUuid|$mappedPkg|") && it.key.substringAfterLast("|") == featureSuffix
            }
        matched.forEach {
            it.value.forEach { key -> dedupClear(key) }
            registeredDedupKeys.remove(it.key)
        }
    }

    /** 清除 core 的锁屏去重登记（结束包 / 合并失败时调用）。 */
    private fun dedupClear(dedupKey: String) {
        if (!NativeCore.isReady()) return
        try {
            NativeCore.dedup(2, dedupKey, 0L)
        } catch (_: Exception) {
        }
    }
}
