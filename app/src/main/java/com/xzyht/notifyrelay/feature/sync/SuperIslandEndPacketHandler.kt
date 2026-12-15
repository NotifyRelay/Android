package com.xzyht.notifyrelay.feature.sync

import android.content.Context
import android.os.Build
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.feature.device.service.DeviceConnectionManagerSingleton
import com.xzyht.notifyrelay.feature.notification.superisland.notification.LiveUpdatesNotificationManager
import com.xzyht.notifyrelay.feature.notification.superisland.replica.FloatingReplicaManager
import com.xzyht.notifyrelay.feature.notification.superisland.replica.ReplicaDisplayCache
import com.xzyht.notifyrelay.feature.notification.superisland.store.SuperIslandSourceStore

/**
 * 超级岛入站结束包处理。
 *
 * 按优先级定位并移除远端载荷与去重登记：显式完整 sourceId → 显式特征后缀匹配 → 设备与包名前缀 →
 * 当前 sourceKey 兜底；每条被移除的来源同步关闭展示缓存、浮窗/通知与 Live Updates。
 */
internal object SuperIslandEndPacketHandler {
    /**
     * 处理结束包。
     *
     * @return true 表示结束包已处理；false 表示结束包处理过程抛出异常并已记录，调用方继续按普通包处理。
     */
    fun handle(
        context: Context,
        remoteUuid: String,
        mappedPkg: String,
        featureId: String,
        sourceKey: String,
        explicitFeatureKey: String?,
    ): Boolean {
        DeviceConnectionManagerSingleton.getStateQueryResponder(context).removeKey(remoteUuid, featureId)
        try {
            // 优先用显式的 featureKeyValue 进行 dismiss（若有）
            if (!explicitFeatureKey.isNullOrBlank()) {
                try {
                    // 如果显式值看起来像完整的 sourceId（包含分隔符），直接移除
                    if (explicitFeatureKey.contains("|")) {
                        dismissBySourceId(explicitFeatureKey)
                        SuperIslandSourceStore.removeExact(explicitFeatureKey)
                        SuperIslandLockScreenDedup.clearBySource(sourceKey)
                        Logger.i("超级岛", "收到终止通知(显式完整 sourceId)，移除去重缓存: source=$explicitFeatureKey")
                        return true
                    }

                    // 否则将其视为 featureId 后缀，尝试按后缀查找并移除匹配的完整 sourceId
                    val matched = SuperIslandSourceStore.removeByFeatureKey(explicitFeatureKey)
                    if (matched.isNotEmpty()) {
                        matched.forEach { rid ->
                            try {
                                dismissBySourceId(rid)
                            } catch (_: Exception) {
                            }
                            SuperIslandLockScreenDedup.clearBySuffix(remoteUuid, mappedPkg, rid.substringAfterLast("|"))
                            Logger.i("超级岛", "收到终止通知(显式 featureKey 匹配)，移除并关闭通知: $rid -> featureKey=$explicitFeatureKey")
                        }
                        return true
                    }
                    // 若未匹配到，再继续落到后续的前缀匹配/兜底逻辑
                } catch (_: Exception) {
                }
            }

            // 如果没有显式 featureKey，尝试在远端存储中查找可能已存在的 sourceId（按 deviceUuid|mappedPkg 前缀匹配）
            val removedKeys = SuperIslandSourceStore.removeByDeviceAndPkgPrefix(remoteUuid, mappedPkg)
            if (removedKeys.isNotEmpty()) {
                removedKeys.forEach { rid ->
                    try {
                        dismissBySourceId(rid)
                    } catch (_: Exception) {
                    }
                    // 同步移除去重缓存（若存在）
                    SuperIslandLockScreenDedup.clearBySuffix(remoteUuid, mappedPkg, rid.substringAfterLast("|"))
                    Logger.i("超级岛", "收到终止通知，按前缀移除并关闭通知: $rid")
                }
                return true
            }

            // 最后兜底：按照当前计算的 sourceKey 进行移除（可能无对应），以防漏掉
            try {
                dismissBySourceId(sourceKey)
            } catch (_: Exception) {
            }
            SuperIslandLockScreenDedup.clearBySource(sourceKey)
            Logger.i("超级岛", "收到终止通知(兜底)，尝试移除: $sourceKey")
            return true
        } catch (e: Exception) {
            Logger.w("超级岛", "处理结束包时出错: ${e.message}")
            return false
        }
    }

    private fun dismissBySourceId(sourceId: String) {
        // 结束包：同步移除「当前展示内容」缓存，避免切换通道时把已结束的条目重新展示出来
        ReplicaDisplayCache.remove(sourceId)
        FloatingReplicaManager.dismissBySource(sourceId)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            LiveUpdatesNotificationManager.dismiss(sourceId)
        }
    }
}
