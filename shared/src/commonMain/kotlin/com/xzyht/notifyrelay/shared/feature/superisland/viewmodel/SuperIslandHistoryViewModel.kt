package com.xzyht.notifyrelay.shared.feature.superisland.viewmodel

import androidx.lifecycle.viewModelScope
import androidx.paging.PagingSource
import com.xzyht.notifyrelay.domain.feature.notification.history.AppIconInfo
import com.xzyht.notifyrelay.domain.feature.notification.history.GroupedSuperIslandHistory
import com.xzyht.notifyrelay.domain.feature.notification.history.SuperIslandHistoryEntry
import com.xzyht.notifyrelay.domain.feature.notification.history.SuperIslandHistoryPort
import com.xzyht.notifyrelay.shared.feature.notification.viewmodel.GroupedHistoryViewModel
import kotlinx.coroutines.launch

/**
 * 超级岛历史页的 ViewModel（平台无关）。
 *
 * 分组流与组内条目缓存由 [GroupedHistoryViewModel] 提供；本类补历史增删与条目详情。
 */
class SuperIslandHistoryViewModel(
    private val port: SuperIslandHistoryPort,
) : GroupedHistoryViewModel<GroupedSuperIslandHistory, SuperIslandHistoryEntry>() {
    init {
        observeIcons(port.iconUpdates)
        observeHistoryChanged(port.historyChanged)
    }

    override fun pagingSourceOf(): PagingSource<Int, GroupedSuperIslandHistory> = port.pagingSource()

    override suspend fun appIconsOf(packageNames: List<String>): Map<String, AppIconInfo> = port.appIcons(packageNames)

    override suspend fun groupEntriesOf(groupKey: String): List<SuperIslandHistoryEntry> = port.groupEntries(groupKey)

    override fun groupKeyOf(group: GroupedSuperIslandHistory): String = group.packageName

    override fun headerEntriesOf(group: GroupedSuperIslandHistory): List<SuperIslandHistoryEntry> = group.entries

    /** 删除单条历史；重建由端口推送的 historyChanged 驱动。 */
    fun deleteEntry(id: Long) {
        viewModelScope.launch { port.deleteEntry(id) }
    }

    /** 删除整组历史；重建由端口推送的 historyChanged 驱动。 */
    fun deleteGroup(packageName: String) {
        viewModelScope.launch { port.deleteGroup(packageName) }
    }

    /** 清空历史；重建由端口推送的 historyChanged 驱动。 */
    fun clearHistory() {
        viewModelScope.launch { port.clearHistory() }
    }

    suspend fun loadEntryDetail(id: Long): SuperIslandHistoryEntry? = port.loadEntryDetail(id)
}
