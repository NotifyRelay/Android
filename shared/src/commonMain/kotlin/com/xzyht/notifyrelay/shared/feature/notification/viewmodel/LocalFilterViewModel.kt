package com.xzyht.notifyrelay.shared.feature.notification.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xzyht.notifyrelay.domain.feature.notification.filter.FilterEntry
import com.xzyht.notifyrelay.domain.feature.notification.filter.LocalFilterPort
import kotlinx.coroutines.launch

/**
 * 本机通知过滤设置的状态与操作承载（平台无关）。
 *
 * 过滤数据经 [LocalFilterPort] 提供，本类不持有平台上下文。
 */
class LocalFilterViewModel(
    private val port: LocalFilterPort,
) : ViewModel() {
    val filterSelf = PortBackedState(read = { port.filterSelf }, write = { port.filterSelf = it })

    val filterOngoing = PortBackedState(read = { port.filterOngoing }, write = { port.filterOngoing = it })

    val filterNoTitleOrText = PortBackedState(read = { port.filterNoTitleOrText }, write = { port.filterNoTitleOrText = it })

    val filterImportanceNone = PortBackedState(read = { port.filterImportanceNone }, write = { port.filterImportanceNone = it })

    var allEntries by mutableStateOf<List<FilterEntry>>(emptyList())
        private set

    var enabledEntries by mutableStateOf<Set<FilterEntry>>(emptySet())
        private set

    val builtinKeywords: Set<String> = port.builtinKeywords()
    val builtinPackages: Set<String> = port.defaultPackageFilters()

    fun load() {
        viewModelScope.launch {
            allEntries = port.entries().toList()
            enabledEntries = port.enabledEntries()
        }
    }

    fun updateFilterSelf(value: Boolean) = filterSelf.update(value)

    fun updateFilterOngoing(value: Boolean) = filterOngoing.update(value)

    fun updateFilterNoTitleOrText(value: Boolean) = filterNoTitleOrText.update(value)

    fun updateFilterImportanceNone(value: Boolean) = filterImportanceNone.update(value)

    fun setEntryEnabled(
        entry: FilterEntry,
        enabled: Boolean,
    ) {
        viewModelScope.launch {
            port.setEntryEnabled(entry, enabled)
            enabledEntries = port.enabledEntries()
        }
    }

    fun addEntry(
        keyword: String,
        packageName: String,
    ) {
        viewModelScope.launch {
            port.addEntry(keyword, packageName)
            allEntries = port.entries().toList()
            enabledEntries = port.enabledEntries()
        }
    }

    fun removeEntry(
        keyword: String,
        packageName: String,
    ) {
        viewModelScope.launch {
            port.removeEntry(keyword, packageName)
            allEntries = port.entries().toList()
            enabledEntries = port.enabledEntries()
        }
    }
}
