package notifyrelay.desktop.platform.superisland

import androidx.paging.PagingSource
import com.xzyht.notifyrelay.nativecore.device.appsync.RemoteAppIconCache
import kotlinx.coroutines.flow.StateFlow
import notifyrelay.data.database.history.SuperIslandHistoryStore
import notifyrelay.data.database.paging.SuperIslandHistoryPagingSource
import notifyrelay.data.database.repository.DatabaseRepository
import notifyrelay.desktop.platform.appslist.DesktopIconCodecPort
import notifyrelay.domain.feature.notification.history.AppIconInfo
import notifyrelay.domain.feature.notification.history.GroupedSuperIslandHistory
import notifyrelay.domain.feature.notification.history.HistoryChangeSignal
import notifyrelay.domain.feature.notification.history.SuperIslandHistoryEntry
import notifyrelay.domain.feature.notification.history.SuperIslandHistoryPort

/**
 * 桌面端超级岛历史端口。
 *
 * 分页源、详情读取与清空均复用公共实现；[appIcons] 取应用表中的应用名
 * 与图标缓存（与通知历史、弹幕层同源）。
 */
class DesktopSuperIslandHistoryPort(
    private val repository: DatabaseRepository,
) : HistoryChangeSignal(),
    SuperIslandHistoryPort {
    override val iconUpdates: StateFlow<Pair<String, Long>?> get() = RemoteAppIconCache.iconUpdates

    override fun pagingSource(): PagingSource<Int, GroupedSuperIslandHistory> = SuperIslandHistoryPagingSource(repository)

    override suspend fun appIcons(packageNames: List<String>): Map<String, AppIconInfo> =
        packageNames.associateWith { packageName ->
            AppIconInfo(
                appName = repository.getAppByPackageName(packageName)?.appName?.takeIf { it.isNotBlank() } ?: packageName,
                icon = RemoteAppIconCache.cachedBytes(packageName)?.let { DesktopIconCodecPort.decodeToBitmap(it) },
            )
        }

    override suspend fun groupEntries(packageName: String): List<SuperIslandHistoryEntry> = SuperIslandHistoryStore.loadGroupEntries(packageName, GROUP_ENTRY_LIMIT)

    override suspend fun loadEntryDetail(id: Long): SuperIslandHistoryEntry? = SuperIslandHistoryStore.loadEntryDetail(id)

    override suspend fun deleteEntry(id: Long) {
        repository.deleteSuperIslandHistoryById(id)
        bumpHistoryChanged()
    }

    override suspend fun deleteGroup(packageName: String) {
        repository.deleteSuperIslandHistoryByGroup(packageName.takeIf { it != SuperIslandHistoryStore.UNKNOWN_PACKAGE_LABEL })
        bumpHistoryChanged()
    }

    override suspend fun clearHistory() {
        repository.deleteOldSuperIslandHistory(0)
        bumpHistoryChanged()
    }

    private companion object {
        /** 单组全量取回的条数上限。 */
        const val GROUP_ENTRY_LIMIT = 600
    }
}
