package com.xzyht.notifyrelay.feature.notification.superisland.floating

import androidx.compose.runtime.Stable
import com.xzyht.notifyrelay.superislandui.island.model.component.MediaProgress
import com.xzyht.notifyrelay.superislandui.island.model.core.ParamV2
import kotlin.math.abs

/**
 * 浮窗条目管理器，管理所有浮窗条目的状态机与对外回调。
 *
 * 条目存储与 Compose 列表由 [FloatingEntryStore] 持有，自动收起与自动移除调度由
 * [FloatingEntryScheduler] 负责。本类协调添加/更新、展开切换、移除、高度更新与清空。
 */
@Stable
class FloatingWindowManager {
    // 高度变化去抖阈值，抑制形变动画期间的逐帧写入
    private val heightUpdateThresholdPx = 4

    private val store = FloatingEntryStore()

    private val scheduler =
        FloatingEntryScheduler(
            store = store,
            onTimeout = { key -> removeEntry(key, FloatingEntryStore.RemovalReason.TIMEOUT) },
            onCollapse = { key -> setEntryExpanded(key, false) },
        )

    /** 条目列表，用于 Compose 渲染。 */
    val entriesList = store.entriesList

    /** 条目数量变为 0 时调用。 */
    var onEntriesEmpty: (() -> Unit)?
        get() = store.onEntriesEmpty
        set(value) {
            store.onEntriesEmpty = value
        }

    /** 单个条目被移除时调用，包含移除原因。 */
    var onEntryRemoved: ((String, RemovalReason) -> Unit)?
        get() = store.onEntryRemoved
        set(value) {
            store.onEntryRemoved = value
        }

    /** 移除原因枚举，见 [FloatingEntryStore.RemovalReason]。 */
    typealias RemovalReason = FloatingEntryStore.RemovalReason

    fun getEntry(key: String): FloatingEntry? = store.getEntry(key)

    /** 添加或更新浮窗条目，并重排自动收起与自动移除任务。 */
    fun addOrUpdateEntry(
        key: String,
        paramV2: ParamV2?,
        paramV2Raw: String?,
        picMap: Map<String, String>?,
        isExpanded: Boolean = false,
        summaryOnly: Boolean = false,
        business: String?,
        title: String? = null,
        text: String? = null,
        appName: String? = null,
        mediaProgress: MediaProgress? = null,
        /** 本条内容在本地被接收的时刻：计时器据此换算到本地时钟。 */
        receivedAtMs: Long = 0L,
    ) {
        // 取消之前的任务
        scheduler.cancelAllTasks(key)
        val currentTime = System.currentTimeMillis()

        val entry =
            store.upsertEntry(
                key = key,
                paramV2 = paramV2,
                paramV2Raw = paramV2Raw,
                picMap = picMap,
                isExpanded = isExpanded,
                summaryOnly = summaryOnly,
                business = business,
                title = title,
                text = text,
                appName = appName,
                mediaProgress = mediaProgress,
                receivedAtMs = receivedAtMs,
                now = currentTime,
            )

        // 如果不是摘要态且处于展开状态，添加自动收起任务
        if (!summaryOnly && entry.isExpanded) {
            scheduler.scheduleCollapse(key)
        }

        // 非媒体条目添加自动移除任务；媒体条目自动移除时间拉长至 45s（大于 30s 轮询刷新周期）：正常播放中
        // 由轮询持续刷新浮窗，长期不变的内容不再周期性"消失一下"；
        // 数据消失且无移除事件时仍会兜底自动移除，不会永久残留
        scheduler.scheduleRemovalByBusiness(key, business)

        store.publishEntries()
    }

    /**
     * 移除浮窗条目。
     *
     * 先取消任务并移除状态，再调用移除回调，最后刷新列表：列表可能触发 onEntriesEmpty 并移除浮窗，
     * 回调因此必须在容器仍存在时取得 Context 清理通知。
     */
    fun removeEntry(
        key: String,
        reason: RemovalReason = RemovalReason.OTHER,
    ) {
        scheduler.cancelAllTasks(key)
        store.removeKey(key)
        store.onEntryRemoved?.invoke(key, reason)
        store.publishEntries()
    }

    /** 切换条目展开/收起状态；摘要态不切换。 */
    fun toggleEntryExpanded(key: String) {
        val entryWithTimestamp = store.snapshot(key)
        if (entryWithTimestamp != null) {
            val currentEntry = entryWithTimestamp.entry
            if (currentEntry.summaryOnly) {
                return
            }
            val isExpanded = !currentEntry.isExpanded
            scheduler.cancelAllTasks(key)
            store.replaceEntry(key, currentEntry.copy(isExpanded = isExpanded), System.currentTimeMillis())
            if (isExpanded) {
                scheduler.scheduleCollapse(key)
            }
            scheduler.scheduleRemovalByBusiness(key, currentEntry.business)
            store.publishEntries()
        }
    }

    /** 设置条目展开状态；摘要态不允许展开。 */
    fun setEntryExpanded(
        key: String,
        isExpanded: Boolean,
    ) {
        val entryWithTimestamp = store.snapshot(key)
        if (entryWithTimestamp != null) {
            val currentEntry = entryWithTimestamp.entry
            val finalIsExpanded = !currentEntry.summaryOnly && isExpanded
            scheduler.cancelAllTasks(key)
            store.replaceEntry(key, currentEntry.copy(isExpanded = finalIsExpanded), System.currentTimeMillis())
            if (finalIsExpanded) {
                scheduler.scheduleCollapse(key)
            }
            scheduler.scheduleRemovalByBusiness(key, currentEntry.business)
            store.publishEntries()
        }
    }

    /**
     * 更新条目的实际高度。
     *
     * 尺寸形变期间该回调每帧触发：变化小于 [heightUpdateThresholdPx] 时忽略，
     * 且就地替换列表元素而非重建整表，避免动画被逐帧打断。
     */
    fun updateEntryHeight(
        key: String,
        height: Int,
    ) {
        val entryWithTimestamp = store.snapshot(key)
        if (entryWithTimestamp != null) {
            val currentEntry = entryWithTimestamp.entry
            if (abs(currentEntry.height - height) < heightUpdateThresholdPx) {
                return
            }
            val updatedEntry = currentEntry.copy(height = height)
            store.replaceEntry(key, updatedEntry, System.currentTimeMillis())
            // 就地替换：条目位置由 initialTimestamp 排序决定，高度变化不改变其位置
            store.replaceHeightInList(key, updatedEntry)
        }
    }

    /** 清空所有条目及其延迟任务，并在此前有条目时触发 onEntriesEmpty。 */
    fun clearAllEntries() {
        store.keys().forEach { key ->
            scheduler.cancelAllTasks(key)
        }
        store.clearEntries()
    }
}
