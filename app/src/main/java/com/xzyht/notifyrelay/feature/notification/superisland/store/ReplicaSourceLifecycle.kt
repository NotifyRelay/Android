package com.xzyht.notifyrelay.feature.notification.superisland.store

/**
 * 超级岛复刻来源状态的生命周期协调。
 *
 * 组合载荷、映射、通知派生状态、超时任务与隐藏条目的清理，使各调用点按同一范围结束来源状态。
 * 关闭意图与屏蔽窗口由 `ReplicaTtlRegistry` 持有，不在此清理范围内。
 */
internal object ReplicaSourceLifecycle {
    /**
     * 结束指定来源的全部复刻登记：移除接收时刻、来源与条目/通知映射、版本、展示标识、内容指纹、注入模式与隐藏条目。
     * 不取消该来源的超时任务；超时任务由关闭入口或下一次调度显式替换。
     */
    fun removeSource(sourceId: String) {
        SuperIslandSourceStore.removeReceivedAt(sourceId)
        SuperIslandMappingStore.removeSourceIdMappings(sourceId)
        ReplicaNotificationState.clearSource(sourceId)
    }

    /**
     * 移除条目键映射，并清理因此不再关联任何条目键的来源的内容指纹。
     *
     * @return 因条目键移除而不再有任何条目键的来源列表；没有来源被移除时返回 null。
     */
    fun removeEntryMapping(entryKey: String): List<String>? {
        val sourceIds = SuperIslandMappingStore.removeSourceIdMapping(entryKey) ?: return null
        sourceIds.forEach { ReplicaNotificationState.lastNotificationFingerprints.remove(it) }
        return sourceIds
    }

    /**
     * 清空全部复刻登记（关闭远端显示 / 列表模式通道切换时使用）：
     * 取消全部超时任务，清空映射、通知 id、版本、展示标识、内容指纹、注入模式与隐藏条目。
     * 载荷由 [SuperIslandSourceStore.clear] 单独清理。
     */
    fun clearAllMappings() {
        ReplicaTimeoutRegistry.clearAll()
        SuperIslandMappingStore.clearAll()
        ReplicaNotificationState.clearAll()
        ReplicaHiddenEntryStore.hiddenEntries.clear()
    }
}
