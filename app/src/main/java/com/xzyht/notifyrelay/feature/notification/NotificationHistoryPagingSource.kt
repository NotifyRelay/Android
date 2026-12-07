package com.xzyht.notifyrelay.feature.notification

import com.xzyht.notifyrelay.data.database.dao.NotificationRecordPreview
import com.xzyht.notifyrelay.data.database.entity.NotificationRecordEntity
import com.xzyht.notifyrelay.data.database.paging.GroupPreview
import com.xzyht.notifyrelay.data.database.paging.GroupedPagingSource
import com.xzyht.notifyrelay.data.database.repository.DatabaseRepository
import com.xzyht.notifyrelay.domain.feature.notification.filter.RemoteFilterPortRegistry
import com.xzyht.notifyrelay.domain.feature.notification.history.GroupedNotifications
import com.xzyht.notifyrelay.domain.feature.notification.history.NotificationHistoryEntry

/**
 * 通知历史分页源：按（映射后的）包名分组，每组内按时间倒序。
 *
 * 分页骨架与超级岛历史共用 [GroupedPagingSource]；本类负责把远端包名映射成本机等价包名，
 * 并把落在同一分组下的多个原包名合并成一个分组。
 */
class NotificationHistoryPagingSource(
    private val repository: DatabaseRepository,
    private val deviceUuid: String,
    private val installedPackages: Set<String>,
) : GroupedPagingSource<GroupedNotifications>() {
    override suspend fun loadGroups(): List<GroupPreview> {
        // 一次取回每包前 N 条与包内总数；映射后的分组由这些行就地聚合
        val rows = repository.getNotificationPreviewsByDevice(deviceUuid, PREVIEW_SIZE)
        if (rows.isEmpty()) return emptyList()
        val accumulators = linkedMapOf<String, GroupAccumulator>()
        for (row in rows) {
            val key = mapPackage(row.record.packageName)
            accumulators.getOrPut(key) { GroupAccumulator() }.add(row)
        }
        previews = accumulators.mapValues { (_, accumulator) -> accumulator.entries() }
        return accumulators
            .map { (key, accumulator) ->
                GroupPreview(key = key, total = accumulator.total, latestTime = accumulator.latestTime)
            }.sortedByDescending { it.latestTime }
    }

    override suspend fun loadPage(groups: List<GroupPreview>): List<GroupedNotifications> =
        groups.map { group ->
            val notifications = previews?.get(group.key).orEmpty()
            GroupedNotifications(
                packageName = group.key,
                appName = notifications.firstOrNull()?.appName?.takeIf { it.isNotBlank() } ?: group.key,
                latestTime = group.latestTime,
                notifications = notifications,
                totalCount = group.total,
            )
        }

    override fun onLoadError(cause: Exception): LoadResult.Error<Int, GroupedNotifications> = LoadResult.Error(cause)

    private fun mapPackage(packageName: String): String = RemoteFilterPortRegistry.current?.mapToLocalPackage(packageName, installedPackages) ?: packageName

    private fun NotificationRecordEntity.toNotificationEntry(): NotificationHistoryEntry =
        NotificationHistoryEntry(
            key = key,
            packageName = packageName,
            appName = appName,
            title = title,
            text = text,
            time = time,
            device = deviceUuid,
        )

    /** 单个分组内的聚合态：头部条目、组内总条数与最新时刻。 */
    private inner class GroupAccumulator {
        /** 头部候选条目，按时间倒序保留前 [PREVIEW_SIZE] 条。 */
        private val head = mutableListOf<NotificationRecordEntity>()

        /** 已计入的原包名到其条数的映射；同一包名只计一次。 */
        private val totalsByPackage = mutableMapOf<String, Int>()

        /** 组内总条数：各原包名条数之和。 */
        val total: Int get() = totalsByPackage.values.sum()

        /** 组内最新时刻。 */
        var latestTime: Long = 0L
            private set

        fun add(row: NotificationRecordPreview) {
            val record = row.record
            totalsByPackage[record.packageName] = row.packageTotal
            if (record.time > latestTime) latestTime = record.time
            head.add(record)
            head.sortByDescending { it.time }
            if (head.size > PREVIEW_SIZE) head.removeAt(head.lastIndex)
        }

        fun entries(): List<NotificationHistoryEntry> = head.map { it.toNotificationEntry() }
    }

    /** 分组键到头部条目的映射，首次加载时建立。 */
    private var previews: Map<String, List<NotificationHistoryEntry>>? = null

    private companion object {
        /** 每组头部条数，与界面收起态展示的条目数一致。 */
        const val PREVIEW_SIZE = 3
    }
}
