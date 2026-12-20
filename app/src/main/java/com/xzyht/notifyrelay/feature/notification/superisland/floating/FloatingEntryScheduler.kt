package com.xzyht.notifyrelay.feature.notification.superisland.floating

import android.os.Handler
import android.os.Looper
import com.xzyht.notifyrelay.domain.feature.notification.superisland.replica.ReplicaTiming

/**
 * 浮窗条目的自动收起与自动移除调度。
 *
 * 展开的非摘要条目在 [ReplicaTiming.EXPANDED_DURATION_MS] 后自动收起；
 * 非媒体条目与媒体条目分别按 [ReplicaTiming.viewTtlMs] 调度超时移除。
 * 时限全部取自 ReplicaTiming，两端共用同一份契约。
 */
internal class FloatingEntryScheduler(
    private val store: FloatingEntryStore,
    private val onTimeout: (String) -> Unit,
    private val onCollapse: (String) -> Unit,
    private val handler: Handler = Handler(Looper.getMainLooper()),
) {
    /** 安排自动收起任务；条目不存在时不调度。 */
    fun scheduleCollapse(key: String) {
        val delayMs = ReplicaTiming.EXPANDED_DURATION_MS
        val entryWithTimestamp = store.snapshot(key) ?: return

        val runnable =
            Runnable {
                val currentEntry = store.snapshot(key)?.entry
                if (currentEntry != null && !currentEntry.summaryOnly && currentEntry.isExpanded) {
                    onCollapse(key)
                }
            }

        entryWithTimestamp.collapseRunnable = runnable
        handler.postDelayed(runnable, delayMs)
    }

    /** 安排自动移除任务；条目不存在时不调度。 */
    fun scheduleRemoval(
        key: String,
        delayMs: Long,
    ) {
        val entryWithTimestamp = store.snapshot(key) ?: return

        val runnable = Runnable { onTimeout(key) }

        entryWithTimestamp.removalRunnable = runnable
        handler.postDelayed(runnable, delayMs)
    }

    /** 按业务类型调度自动移除：媒体条目使用更长的兜底时限。 */
    fun scheduleRemovalByBusiness(
        key: String,
        business: String?,
    ) {
        scheduleRemoval(key, ReplicaTiming.viewTtlMs(business == "media"))
    }

    /** 取消条目的自动收起与自动移除任务。 */
    fun cancelAllTasks(key: String) {
        val entryWithTimestamp = store.snapshot(key) ?: return

        entryWithTimestamp.collapseRunnable?.let {
            handler.removeCallbacks(it)
            entryWithTimestamp.collapseRunnable = null
        }
        entryWithTimestamp.removalRunnable?.let {
            handler.removeCallbacks(it)
            entryWithTimestamp.removalRunnable = null
        }
    }
}
