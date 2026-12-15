package com.xzyht.notifyrelay.desktop.platform.superisland

import androidx.paging.PagingSource
import com.xzyht.notifyrelay.core.device.appsync.RemoteAppIconCache
import com.xzyht.notifyrelay.data.database.dao.AppDao
import com.xzyht.notifyrelay.data.database.history.SuperIslandHistoryStore
import com.xzyht.notifyrelay.data.database.paging.SuperIslandHistoryPagingSource
import com.xzyht.notifyrelay.data.database.repository.SuperIslandHistoryRepository
import com.xzyht.notifyrelay.desktop.platform.appslist.DesktopIconCodecPort
import com.xzyht.notifyrelay.domain.feature.notification.history.AppIconInfo
import com.xzyht.notifyrelay.domain.feature.notification.history.GroupedSuperIslandHistory
import com.xzyht.notifyrelay.domain.feature.notification.history.HistoryChangeSignal
import com.xzyht.notifyrelay.domain.feature.notification.history.SuperIslandHistoryEntry
import com.xzyht.notifyrelay.domain.feature.notification.history.SuperIslandHistoryPort
import kotlinx.coroutines.flow.StateFlow

/**
 * 桌面端超级岛历史端口。
 *
 * 分页源、详情读取与清空均复用公共实现；[appIcons] 取应用表中的应用名
 * 与图标缓存（与通知历史、弹幕层同源）。
 */
class DesktopSuperIslandHistoryPort(
    private val appDao: AppDao,
    private val historyRepository: SuperIslandHistoryRepository,
) : HistoryChangeSignal(),
    SuperIslandHistoryPort {
    override val iconUpdates: StateFlow<Pair<String, Long>?> get() = RemoteAppIconCache.iconUpdates

    override fun pagingSource(): PagingSource<Int, GroupedSuperIslandHistory> = SuperIslandHistoryPagingSource(historyRepository)

    override suspend fun appIcons(packageNames: List<String>): Map<String, AppIconInfo> =
        packageNames.associateWith { packageName ->
            AppIconInfo(
                appName = appDao.getByPackageName(packageName)?.appName?.takeIf { it.isNotBlank() } ?: packageName,
                icon = RemoteAppIconCache.cachedBytes(packageName)?.let { DesktopIconCodecPort.decodeToBitmap(it) },
            )
        }

    override suspend fun groupEntries(packageName: String): List<SuperIslandHistoryEntry> = SuperIslandHistoryStore.loadGroupEntries(packageName, GROUP_ENTRY_LIMIT)

    override suspend fun loadEntryDetail(id: Long): SuperIslandHistoryEntry? = SuperIslandHistoryStore.loadEntryDetail(id)

    override suspend fun deleteEntry(id: Long) {
        historyRepository.deleteSuperIslandHistoryById(id)
        bumpHistoryChanged()
    }

    override suspend fun deleteGroup(packageName: String) {
        historyRepository.deleteSuperIslandHistoryByGroup(packageName.takeIf { it != SuperIslandHistoryStore.UNKNOWN_PACKAGE_LABEL })
        bumpHistoryChanged()
    }

    override suspend fun clearHistory() {
        historyRepository.deleteOldSuperIslandHistory(0)
        bumpHistoryChanged()
    }

    private companion object {
        /** 单组全量取回的条数上限。 */
        const val GROUP_ENTRY_LIMIT = 600
    }
}
