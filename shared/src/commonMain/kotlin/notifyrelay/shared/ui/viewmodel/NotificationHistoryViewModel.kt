package notifyrelay.shared.ui.viewmodel

import androidx.lifecycle.viewModelScope
import androidx.paging.PagingSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import notifyrelay.domain.feature.notification.history.AppIconInfo
import notifyrelay.domain.feature.notification.history.GroupedNotifications
import notifyrelay.domain.feature.notification.history.NotificationHistoryEntry
import notifyrelay.domain.feature.notification.history.NotificationHistoryPort
import notifyrelay.domain.feature.notification.history.NotificationHistoryUiState

/**
 * 通知历史页的 ViewModel（平台无关）。
 *
 * 分组流与组内条目缓存由 [GroupedHistoryViewModel] 提供；本类补设备切换与历史增删。
 */
class NotificationHistoryViewModel(
    private val port: NotificationHistoryPort,
) : GroupedHistoryViewModel<GroupedNotifications, NotificationHistoryEntry>() {
    private val _uiState = MutableStateFlow(NotificationHistoryUiState())
    val uiState: StateFlow<NotificationHistoryUiState> = _uiState.asStateFlow()

    /** 已安装包名集合，参与分组时的包名映射。 */
    private val installedPackagesFlow = MutableStateFlow<Set<String>>(emptySet())
    val installedPackagesState: StateFlow<Set<String>> = installedPackagesFlow.asStateFlow()

    /** 当前设备；分页源按它取历史，切换时由端口推送 historyChanged 触发重建。 */
    private val deviceFlow = MutableStateFlow(LOCAL_DEVICE)

    init {
        viewModelScope.launch {
            _uiState.update { it.copy(deviceList = port.deviceList()) }
            installedPackagesFlow.value = port.installedPackages()
            // 分页源按已安装包集合做包名映射，集合到位后必须重建，否则映射按空集合退化
            refresh()
        }
        observeIcons(port.iconUpdates)
        observeHistoryChanged(port.historyChanged)
    }

    /** 切换历史设备；同一设备重复调用不重查。 */
    fun loadNotifications(device: String) {
        if (deviceFlow.value == device) return
        deviceFlow.value = device
        _uiState.update { it.copy(selectedDevice = device, isLoading = true, error = null) }
        viewModelScope.launch {
            port.selectDevice(device)
            _uiState.update { it.copy(deviceList = port.deviceList(), isLoading = false) }
        }
    }

    override fun pagingSourceOf(): PagingSource<Int, GroupedNotifications> = port.pagingSource(deviceFlow.value, installedPackagesFlow.value)

    override suspend fun appIconsOf(packageNames: List<String>): Map<String, AppIconInfo> = port.appIcons(packageNames)

    override suspend fun groupEntriesOf(groupKey: String): List<NotificationHistoryEntry> = port.groupEntries(groupKey)

    override fun groupKeyOf(group: GroupedNotifications): String = group.packageName

    override fun headerEntriesOf(group: GroupedNotifications): List<NotificationHistoryEntry> = group.notifications

    /** 删除单条通知；重建由端口推送的 historyChanged 驱动。 */
    fun deleteNotification(key: String) {
        viewModelScope.launch { port.deleteNotification(key) }
    }

    /** 删除整组通知；重建由端口推送的 historyChanged 驱动。 */
    fun deleteGroup(packageName: String) {
        viewModelScope.launch { port.deleteGroup(packageName) }
    }

    /** 清空历史；重建由端口推送的 historyChanged 驱动。 */
    fun clearHistory() {
        viewModelScope.launch { port.clearHistory() }
    }

    private companion object {
        /** 本机设备键。 */
        const val LOCAL_DEVICE = "本机"
    }
}
