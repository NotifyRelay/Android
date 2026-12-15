package com.xzyht.notifyrelay.feature.notification.superisland.store

import java.util.concurrent.ConcurrentHashMap

/**
 * 超级岛来源与浮窗条目、系统通知 id 的映射登记表。
 *
 * 一个 sourceId 可关联多个条目键与多个通知 id；条目键可关联单个通知 id。
 */
internal object SuperIslandMappingStore {
    private val sourceIdToEntryKeyMap = ConcurrentHashMap<String, MutableSet<String>>()

    /** 条目键到通知 id 的登记；取消通知、移除条目或清空映射时移除。 */
    val entryKeyToNotificationId = ConcurrentHashMap<String, Int>()

    private val sourceIdToNotificationIds = ConcurrentHashMap<String, MutableSet<Int>>()

    /** 为来源登记条目键；可选同时登记一个通知 id。来源为空白时不登记。 */
    fun addSourceIdMapping(
        sourceId: String,
        entryKey: String,
        notificationId: Int? = null,
    ) {
        if (sourceId.isNotBlank()) {
            sourceIdToEntryKeyMap.computeIfAbsent(sourceId) { ConcurrentHashMap.newKeySet() }.add(entryKey)
            if (notificationId != null) {
                sourceIdToNotificationIds.computeIfAbsent(sourceId) { ConcurrentHashMap.newKeySet() }.add(notificationId)
            }
        }
    }

    /**
     * 移除条目键在所有来源下的登记。
     *
     * @return 因条目键移除而不再有任何条目键的来源列表；没有来源被移除时返回 null。
     *   返回来源的通知 id 集合同时移除；调用方负责清理这些来源的内容指纹。
     */
    fun removeSourceIdMapping(key: String): List<String>? {
        val sourceIdsToRemove = mutableListOf<String>()

        sourceIdToEntryKeyMap.forEach { (sourceId, keys) ->
            if (keys.contains(key)) {
                sourceIdToEntryKeyMap.compute(sourceId) { _, currentKeys ->
                    if (currentKeys != null) {
                        currentKeys.remove(key)
                        if (currentKeys.isEmpty()) {
                            sourceIdsToRemove.add(sourceId)
                            null
                        } else {
                            currentKeys
                        }
                    } else {
                        null
                    }
                }
            }
        }

        sourceIdsToRemove.forEach {
            sourceIdToNotificationIds.remove(it)
        }

        return if (sourceIdsToRemove.isNotEmpty()) {
            sourceIdsToRemove
        } else {
            null
        }
    }

    fun getSourceIdEntryKeys(sourceId: String): List<String>? = sourceIdToEntryKeyMap[sourceId]?.toList()

    fun getNotificationIdsBySourceId(sourceId: String): List<Int>? = sourceIdToNotificationIds[sourceId]?.toList()

    /** 当前已登记的全部远端 sourceId（用于按通道批量关闭通知）。 */
    fun getAllSourceIds(): List<String> = sourceIdToEntryKeyMap.keys.toList()

    /** 清空全部来源、条目键与通知 id 映射。 */
    fun clearAll() {
        sourceIdToEntryKeyMap.clear()
        entryKeyToNotificationId.clear()
        sourceIdToNotificationIds.clear()
    }

    /** 移除来源的通知 id 集合并返回被移除的 id；调用方负责清理内容指纹。 */
    fun removeNotificationIdsBySourceId(sourceId: String): List<Int>? = sourceIdToNotificationIds.remove(sourceId)?.toList()

    /** 移除来源的条目键、通知 id 与条目键到通知 id 的登记。 */
    fun removeSourceIdMappings(sourceId: String) {
        sourceIdToNotificationIds.remove(sourceId)
        val entryKeys = sourceIdToEntryKeyMap.remove(sourceId)
        entryKeys?.forEach { entryKey ->
            entryKeyToNotificationId.remove(entryKey)
        }
    }

    fun findSourceIdByNotificationId(notificationId: Int): String? {
        for ((sourceId, notificationIds) in sourceIdToNotificationIds) {
            if (notificationIds.contains(notificationId)) {
                return sourceId
            }
        }
        val entryKey = entryKeyToNotificationId.entries.find { it.value == notificationId }?.key
        if (entryKey != null) {
            for ((sourceId, keys) in sourceIdToEntryKeyMap) {
                if (keys.contains(entryKey)) {
                    return sourceId
                }
            }
        }
        return null
    }
}
