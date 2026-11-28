package notifyrelay.domain.feature.notification.history

/** 通知历史条目（平台无关视图）。 */
data class NotificationHistoryEntry(
    val key: String,
    val packageName: String,
    val appName: String?,
    val title: String?,
    val text: String?,
    val time: Long,
    val device: String,
)

/**
 * 按应用分组的通知历史。
 *
 * [notifications] 只装分组头部条目；[totalCount] 给出组内实际条数，
 * 头部之外的条目经页面的组内分页入口按需取回。
 */
data class GroupedNotifications(
    val packageName: String,
    val appName: String,
    val latestTime: Long,
    val notifications: List<NotificationHistoryEntry>,
    val totalCount: Int = notifications.size,
    val isExpanded: Boolean = false,
)

/** 通知历史 UI 状态。 */
data class NotificationHistoryUiState(
    val selectedDevice: String = "本机",
    val deviceList: List<String> = listOf("本机"),
    val isLoading: Boolean = false,
    val error: String? = null,
)

/** 超级岛历史条目（平台无关视图）。 */
data class SuperIslandHistoryEntry(
    val id: Long,
    val sourceDeviceUuid: String? = null,
    val originalPackage: String? = null,
    val mappedPackage: String? = null,
    val appName: String? = null,
    val title: String? = null,
    val text: String? = null,
    val paramV2Raw: String? = null,
    val picMap: Map<String, String> = emptyMap(),
    val rawPayload: String? = null,
    val featureId: String? = null,
)

/**
 * 按应用分组的超级岛历史。
 *
 * [entries] 只装分组头部条目；[totalCount] 给出组内实际条数，
 * 头部之外的条目经页面的组内分页入口按需取回。
 */
data class GroupedSuperIslandHistory(
    val packageName: String,
    val appName: String?,
    val latestTime: Long,
    val entries: List<SuperIslandHistoryEntry>,
    val totalCount: Int = entries.size,
    val isExpanded: Boolean = false,
)

/** 超级岛历史 UI 状态。 */
data class SuperIslandHistoryUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
)
