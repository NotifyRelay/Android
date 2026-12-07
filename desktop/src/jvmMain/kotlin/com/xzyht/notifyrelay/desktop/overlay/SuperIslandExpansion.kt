package com.xzyht.notifyrelay.desktop.overlay

import androidx.compose.runtime.mutableLongStateOf
import com.xzyht.notifyrelay.domain.feature.notification.superisland.replica.ReplicaTiming

/**
 * 单条超级岛的展开状态。
 *
 * 展开与收起由 [OverlayClock] 按墙钟推进，与通知卡片同一套计时；
 * 组合树只读展开结果，不写状态、不自行 delay。
 */
internal class SuperIslandExpansionState {
    /** 最近一次展开时刻；null 表示处于收起态。 */
    private var expandedAtMs: Long? = null

    /** 最近一次展开所对应的内容标识；内容变化时重新展开。 */
    private var expandedFor: String? = null

    /**
     * 展开态的可观察标记。
     *
     * 组合树读它建立快照观察；状态变化时改写它，组合树据此重组。
     */
    val revision = mutableLongStateOf(0L)

    /**
     * 当前是否处于展开态。
     *
     * 只读：不在组合期间推进状态。内容变化与新条目由 [tick] 登记。
     */
    fun isExpanded(summaryOnly: Boolean): Boolean {
        if (summaryOnly) return false
        revision.longValue
        return expandedAtMs != null
    }

    /** 用户点击：重新展开并重置计时。 */
    fun expand() {
        expandedAtMs = OverlayClock.now()
        revision.longValue = revision.longValue + 1
    }

    /**
     * 由 [OverlayClock] 每周期调用。
     *
     * @param now 当前时刻
     * @param contentKey 当前内容标识；与登记值不同即视为新内容并重新展开
     * @param summaryOnly 摘要类业务永不展开
     */
    fun tick(
        now: Long,
        contentKey: String,
        summaryOnly: Boolean,
    ) {
        if (summaryOnly) {
            if (expandedAtMs != null) {
                expandedAtMs = null
                revision.longValue = revision.longValue + 1
            }
            expandedFor = contentKey
            return
        }
        if (expandedFor != contentKey) {
            // 新内容：重新展开并重置计时
            expandedFor = contentKey
            expandedAtMs = now
            revision.longValue = revision.longValue + 1
            return
        }
        val at = expandedAtMs ?: return
        if (now - at < ReplicaTiming.EXPANDED_DURATION_MS) return
        expandedAtMs = null
        revision.longValue = revision.longValue + 1
    }
}

/**
 * 各超级岛展开状态的进程级持有者。
 *
 * 与通知卡片同理：状态不能挂在组合树，录制器重建会把它清掉。
 */
internal object SuperIslandExpansionHolder {
    private val states = mutableMapOf<String, SuperIslandExpansionState>()

    init {
        OverlayClock.register { now ->
            // 内容标识与业务类型由持有者从状态源现取：
            // 组合期间只读，不写任何计时状态
            val entries = DesktopOverlayStore.superIslands
            val snapshot = synchronized(this) { states.entries.toList() }
            snapshot.forEach { (key, state) ->
                val entry = entries[key]
                if (entry == null) {
                    // 条目已消失：等待 release，不推进计时
                    return@forEach
                }
                state.tick(now, contentKeyOf(entry), isSummaryOnly(entry))
            }
        }
    }

    /** 内容标识：与展示内容一一对应，变化即视为新内容。 */
    private fun contentKeyOf(entry: SuperIslandEntry): String = entry.title.orEmpty() + "\u0001" + entry.text.orEmpty() + "\u0001" + entry.paramV2Raw.orEmpty()

    /** 摘要类业务（如手电筒）永不展开。 */
    private fun isSummaryOnly(entry: SuperIslandEntry): Boolean = entry.paramV2Raw?.contains("miui_flashlight") == true

    /** 取得指定来源的展开状态，不存在时创建。 */
    @Synchronized
    fun stateFor(sourceKey: String): SuperIslandExpansionState = states.getOrPut(sourceKey) { SuperIslandExpansionState() }

    /** 条目消失时释放状态，避免按来源无限累积。 */
    @Synchronized
    fun release(sourceKey: String) {
        states.remove(sourceKey)
    }
}
