package com.xzyht.notifyrelay.shared.feature.notification.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xzyht.notifyrelay.domain.feature.notification.filter.RemoteFilterPort
import com.xzyht.notifyrelay.shared.feature.appslist.LocalAppsPort
import kotlinx.coroutines.launch

/**
 * 远端过滤设置的状态与操作承载（平台无关）。
 */
class RemoteFilterViewModel(
    private val port: RemoteFilterPort,
    private val appsPort: LocalAppsPort,
) : ViewModel() {
    // 远端过滤写端口后必须落盘，四个开关共用同一套 afterWrite
    private val persistAfterWrite: (Any?) -> Unit = { viewModelScope.launch { port.save() } }

    val filterMode =
        PortBackedState(
            read = { port.filterMode },
            write = { port.filterMode = it },
            afterWrite = {
                persistAfterWrite(it)
                viewModelScope.launch {
                    filterItems = port.activeFilterList()
                    refreshEnabledKeys()
                }
            },
        )

    val enableDedup =
        PortBackedState(
            read = { port.enableDedup },
            write = { port.enableDedup = it },
            afterWrite = persistAfterWrite,
        )

    val enablePackageGroupMapping =
        PortBackedState(
            read = { port.enablePackageGroupMapping },
            write = { port.enablePackageGroupMapping = it },
            afterWrite = persistAfterWrite,
        )

    val enableLockScreenOnly =
        PortBackedState(
            read = { port.enableLockScreenOnly },
            write = { port.enableLockScreenOnly = it },
            afterWrite = persistAfterWrite,
        )

    var allGroups by mutableStateOf<List<List<String>>>(emptyList())
        private set

    var allGroupEnabled by mutableStateOf<List<Boolean>>(emptyList())
        private set

    var filterItems by mutableStateOf<List<Pair<String, String?>>>(emptyList())
        private set

    var enabledKeys by mutableStateOf<Set<String>>(emptySet())
        private set

    val installedPkgs get() = appsPort.apps

    val defaultGroupSize: Int get() = port.defaultPackageGroups.size

    fun isConfigLoaded(): Boolean = port.isLoaded

    fun ensureLoaded() {
        if (!port.isLoaded) {
            viewModelScope.launch {
                port.load()
                port.isLoaded = true
                syncFromConfig()
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            if (!port.isLoaded) {
                port.load()
                port.isLoaded = true
            }
            syncFromConfig()
        }
    }

    /** 从端口同步全部状态。 */
    fun syncFromConfig() {
        filterMode.refresh(port.filterMode)
        enableDedup.refresh(port.enableDedup)
        enablePackageGroupMapping.refresh(port.enablePackageGroupMapping)
        enableLockScreenOnly.refresh(port.enableLockScreenOnly)
        allGroups = port.defaultPackageGroups + port.customPackageGroups
        allGroupEnabled = port.defaultGroupEnabled + port.customGroupEnabled
        filterItems = port.activeFilterList()
        refreshEnabledKeys()
    }

    private fun refreshEnabledKeys() {
        enabledKeys =
            filterItems
                .filter { (pkg, kw) -> port.isActiveEntryEnabled(pkg, kw ?: "") }
                .map { (pkg, kw) -> pkg + "|" + (kw ?: "") }
                .toSet()
    }

    fun updateFilterMode(value: String) = filterMode.update(value)

    fun updateEnableDedup(value: Boolean) = enableDedup.update(value)

    fun updateEnableLockScreenOnly(value: Boolean) = enableLockScreenOnly.update(value)

    fun updateEnablePackageGroupMapping(value: Boolean) = enablePackageGroupMapping.update(value)

    fun updateGroupEnabled(newEnabled: List<Boolean>) {
        allGroupEnabled = newEnabled
        val defaultSize = defaultGroupSize
        port.defaultGroupEnabled = newEnabled.take(defaultSize)
        port.customGroupEnabled = newEnabled.drop(defaultSize)
        viewModelScope.launch { port.save() }
    }

    fun updateCustomGroups(
        newGroups: List<List<String>>,
        newEnabled: List<Boolean>,
    ) {
        val defaultSize = defaultGroupSize
        allGroups = port.defaultPackageGroups + newGroups.drop(defaultSize)
        allGroupEnabled = newEnabled
        port.customPackageGroups = newGroups.drop(defaultSize)
        port.customGroupEnabled = newEnabled.drop(defaultSize)
        viewModelScope.launch { port.save() }
    }

    fun updateEntryEnabled(
        packageName: String,
        keyword: String,
        enabled: Boolean,
    ) {
        viewModelScope.launch {
            port.setEntryEnabled(packageName, keyword, enabled)
            filterItems = port.activeFilterList()
            refreshEnabledKeys()
        }
    }

    fun addEntry(
        packageName: String,
        keyword: String,
    ) {
        viewModelScope.launch {
            port.addEntry(packageName, keyword)
            filterItems = port.activeFilterList()
        }
    }

    fun removeEntry(
        packageName: String,
        keyword: String,
    ) {
        viewModelScope.launch {
            port.removeEntry(packageName, keyword)
            filterItems = port.activeFilterList()
        }
    }

    fun mapToLocalPackage(
        packageName: String,
        installedPackages: Set<String>,
    ): String = port.mapToLocalPackage(packageName, installedPackages)

    fun isDataLoaded(): Boolean = appsPort.isDataLoaded()

    fun loadApps() {
        viewModelScope.launch { appsPort.load() }
    }
}
