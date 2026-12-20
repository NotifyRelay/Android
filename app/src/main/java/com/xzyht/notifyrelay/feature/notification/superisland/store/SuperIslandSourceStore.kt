package com.xzyht.notifyrelay.feature.notification.superisland.store

import com.xzyht.notifyrelay.superislandui.island.text.DiffSystem
import java.util.concurrent.ConcurrentHashMap

/**
 * 超级岛按 sourceId 聚合的远端载荷存储。
 *
 * 保存每个来源最近一次入站的标题、正文、载荷与图片映射，以及本地接收时刻（计时器据此换算到本地时钟）。
 * [clear] 只清空可由后续入站包重建的远端载荷；通知映射、版本、指纹等生命周期状态由各自的登记表维护。
 */
internal object SuperIslandSourceStore {
    private val store = ConcurrentHashMap<String, DiffSystem.State>()

    /** 各来源内容在本地被接收的时刻；计时器据此把基准换算到本地时钟。 */
    private val receivedAt = ConcurrentHashMap<String, Long>()

    /** 清空远端载荷（可由后续入站包重建）。 */
    @Synchronized
    fun clear() {
        store.clear()
        receivedAt.clear()
    }

    /** 以全量内容写入指定来源的载荷并记录本地接收时刻。 */
    @Synchronized
    fun applyIncoming(
        sourceId: String,
        title: String?,
        text: String?,
        paramV2Raw: String?,
        pics: Map<String, String>,
    ): DiffSystem.State {
        val state = DiffSystem.State(title, text, paramV2Raw, pics.toMutableMap())
        store[sourceId] = state
        receivedAt[sourceId] = System.currentTimeMillis()
        return state
    }

    /** 指定来源内容的本地接收时刻；未登记时为 null。 */
    fun receivedAtOf(sourceId: String): Long? = receivedAt[sourceId]

    /** 清除指定来源的接收时刻；载荷本身保留。 */
    fun removeReceivedAt(sourceId: String) {
        receivedAt.remove(sourceId)
    }

    /**
     * 根据 deviceUuid 和 mappedPkg 前缀寻找并移除匹配的 sourceId 条目，返回被移除的 sourceId 列表。
     * 用于在接收到结束包但 featureId 无法可靠重算时，清理存储并告知上层进行浮窗关闭。
     */
    @Synchronized
    fun removeByDeviceAndPkgPrefix(
        deviceUuid: String,
        mappedPkg: String,
    ): List<String> =
        try {
            val prefix = listOf(deviceUuid, mappedPkg).joinToString("|")
            val toRemove = store.keys.filter { it.startsWith("$prefix|") }
            toRemove.forEach {
                store.remove(it)
                receivedAt.remove(it)
            }
            toRemove
        } catch (_: Exception) {
            emptyList()
        }

    /**
     * 根据 featureKey（特征 ID）后缀查找并移除匹配的 sourceId，返回被移除的 sourceId 列表。
     * 兼容只传入 featureKey 的结束包（例如仅包含 featureKeyValue），用于定位完整的 sourceId。
     */
    @Synchronized
    fun removeByFeatureKey(featureKey: String): List<String> =
        try {
            val suffix = "|$featureKey"
            val toRemove = store.keys.filter { it.endsWith(suffix) || it == featureKey }
            toRemove.forEach {
                store.remove(it)
                receivedAt.remove(it)
            }
            toRemove
        } catch (_: Exception) {
            emptyList()
        }

    /** 精确移除指定 sourceId 的载荷与接收时刻（如果存在），返回是否成功移除载荷。 */
    fun removeExact(sourceId: String): Boolean =
        try {
            receivedAt.remove(sourceId)
            store.remove(sourceId) != null
        } catch (_: Exception) {
            false
        }
}
