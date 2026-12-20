package com.xzyht.notifyrelay.feature.notification.superisland.floating

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import com.xzyht.notifyrelay.superislandui.island.model.component.MediaProgress
import com.xzyht.notifyrelay.superislandui.island.model.core.ParamV2
import java.util.concurrent.ConcurrentHashMap

/**
 * 浮窗条目的状态表。
 *
 * 保存每个条目键的当前 [FloatingEntry]、首次创建时间与最近更新时间；
 * [entriesList] 是按首次创建时间升序排列的 Compose 可观察列表。条目更新保留展开状态与高度，
 * 摘要态强制收起。折叠与移除的延迟任务由 [FloatingEntryScheduler] 管理。
 */
@Stable
class FloatingEntryStore {
    /** 条目映射，记录添加时间。 */
    private val entriesMap = ConcurrentHashMap<String, EntryWithTimestamp>()

    /** 条目列表，用于 Compose 渲染，最新的在末尾。 */
    val entriesList = mutableStateListOf<FloatingEntry>()

    /** 条目数量从非空变为空时调用。 */
    var onEntriesEmpty: (() -> Unit)? = null

    /** 单个条目被移除时调用，包含移除原因。 */
    var onEntryRemoved: ((String, RemovalReason) -> Unit)? = null

    /** 移除原因枚举。 */
    enum class RemovalReason {
        TIMEOUT, // 超时自动移除
        MANUAL, // 用户手动移除（划掉通知等）
        REMOTE, // 远端指令移除
        HIDDEN, // 用户点击通知隐藏（可恢复）
        OTHER, // 其他原因
    }

    /** 条目内部数据：初始创建时间只在首次添加时设置，折叠/移除任务由调度器挂接。 */
    internal data class EntryWithTimestamp(
        val entry: FloatingEntry,
        val initialTimestamp: Long,
        val timestamp: Long,
        var collapseRunnable: Runnable? = null,
        var removalRunnable: Runnable? = null,
    )

    internal fun snapshot(key: String): EntryWithTimestamp? = entriesMap[key]

    internal fun put(
        key: String,
        value: EntryWithTimestamp,
    ) {
        entriesMap[key] = value
    }

    internal fun removeKey(key: String) {
        entriesMap.remove(key)
    }

    internal fun keys(): Set<String> = entriesMap.keys

    internal fun size(): Int = entriesMap.size

    fun getEntry(key: String): FloatingEntry? = entriesMap[key]?.entry

    /** 把条目写入状态表；展开态按既有规则合并：摘要态强制收起，已有条目保留原展开态，新条目取入参。 */
    internal fun upsertEntry(
        key: String,
        paramV2: ParamV2?,
        paramV2Raw: String?,
        picMap: Map<String, String>?,
        isExpanded: Boolean,
        summaryOnly: Boolean,
        business: String?,
        title: String?,
        text: String?,
        appName: String?,
        mediaProgress: MediaProgress?,
        receivedAtMs: Long,
        now: Long,
    ): FloatingEntry {
        // 保留原有条目的isExpanded、isOverlapping和height状态，其他属性使用新传入的值
        // 如果是摘要态，强制设为非展开状态
        val existingEntry = entriesMap[key]?.entry
        val finalIsExpanded =
            if (summaryOnly) {
                // 如果是摘要态，强制设为非展开状态
                false
            } else if (existingEntry != null) {
                // 如果条目已存在，保留原有展开状态
                existingEntry.isExpanded
            } else {
                // 新条目使用传入的状态
                isExpanded
            }

        // 重叠状态不应该被保留，应该始终重新计算
        val finalIsOverlapping = false

        // 保留原有条目的高度信息
        val finalHeight = existingEntry?.height ?: 0

        // 创建新的FloatingEntry，确保所有属性都使用新传入的值，除了isExpanded状态
        val entry =
            FloatingEntry(
                key = key,
                paramV2 = paramV2,
                paramV2Raw = paramV2Raw,
                picMap = picMap,
                isExpanded = finalIsExpanded,
                summaryOnly = summaryOnly,
                business = business,
                title = title,
                text = text,
                appName = appName,
                mediaProgress = mediaProgress,
                receivedAtMs = receivedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
                isOverlapping = finalIsOverlapping,
                height = finalHeight,
            )

        // 记录添加/更新时间：条目已存在时保留原有初始时间戳，只更新 timestamp
        val existingWithTimestamp = entriesMap[key]
        val entryWithTimestamp =
            if (existingWithTimestamp != null) {
                EntryWithTimestamp(
                    entry = entry,
                    initialTimestamp = existingWithTimestamp.initialTimestamp,
                    timestamp = now,
                    collapseRunnable = null,
                    removalRunnable = null,
                )
            } else {
                EntryWithTimestamp(
                    entry = entry,
                    initialTimestamp = now,
                    timestamp = now,
                    collapseRunnable = null,
                    removalRunnable = null,
                )
            }
        entriesMap[key] = entryWithTimestamp
        return entry
    }

    /** 就地更新条目字段（保持位置与初始时间戳）。 */
    internal fun replaceEntry(
        key: String,
        entry: FloatingEntry,
        now: Long,
    ) {
        val existing = entriesMap[key] ?: return
        entriesMap[key] = existing.copy(entry = entry, timestamp = now)
    }

    /** 更新高度时仅替换列表中的对应元素，保持条目位置。 */
    internal fun replaceHeightInList(
        key: String,
        entry: FloatingEntry,
    ) {
        val index = entriesList.indexOfFirst { it.key == key }
        if (index >= 0) {
            entriesList[index] = entry
        }
    }

    /**
     * 重建按初始时间戳升序排列的条目列表，最新的在底部。
     * 列表从非空变为空时触发 [onEntriesEmpty]。
     */
    internal fun publishEntries() {
        val previousSize = entriesList.size
        entriesList.clear()
        val sortedEntries =
            entriesMap.values
                .sortedBy { it.initialTimestamp }
                .map { it.entry }
        entriesList.addAll(sortedEntries)
        if (previousSize > 0 && entriesList.isEmpty()) {
            onEntriesEmpty?.invoke()
        }
    }

    /** 清空状态表与列表，并在此前有条目时触发 [onEntriesEmpty]。 */
    internal fun clearEntries() {
        val previousSize = entriesMap.size
        entriesMap.clear()
        entriesList.clear()
        if (previousSize > 0) {
            onEntriesEmpty?.invoke()
        }
    }
}
