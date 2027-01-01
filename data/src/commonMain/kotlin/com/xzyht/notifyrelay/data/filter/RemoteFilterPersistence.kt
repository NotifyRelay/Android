package com.xzyht.notifyrelay.data.filter

import com.xzyht.notifyrelay.data.AppPreferences
import com.xzyht.notifyrelay.data.PrefNamespace
import com.xzyht.notifyrelay.data.database.entity.BlackListEntryEntity
import com.xzyht.notifyrelay.data.database.entity.PackageGroupEntity
import com.xzyht.notifyrelay.data.database.entity.WhiteListEntryEntity
import com.xzyht.notifyrelay.data.database.repository.DatabaseRepository
import com.xzyht.notifyrelay.data.prefBoolean
import com.xzyht.notifyrelay.data.prefString

/** 远端过滤的标量配置，存放于 `app_config` 的 FILTER 命名空间。 */
internal data class RemoteFilterScalars(
    val enablePackageGroupMapping: Boolean,
    val filterMode: String,
    val enableDedup: Boolean,
    val enablePeerMode: Boolean,
    val enableLockScreenOnly: Boolean,
)

/** 远端黑白名单及启用条目；名单内容为包名与可选关键词。 */
internal data class RemoteFilterLists(
    val blackList: List<Pair<String, String?>>,
    val blackListEnabled: Set<String>,
    val whiteList: List<Pair<String, String?>>,
    val whiteListEnabled: Set<String>,
)

/** 包名等价组的启用状态与自定义组。 */
internal data class RemoteFilterPackageGroups(
    val defaultGroupEnabled: List<Boolean>,
    val customPackageGroups: List<List<String>>,
    val customGroupEnabled: List<Boolean>,
)

/**
 * 远端过滤配置持久化映射：标量配置经 [AppPreferences] 写入 FILTER 命名空间，
 * 黑白名单与包名等价组经 [DatabaseRepository] 暴露的名单 DAO 写入独立表。
 */
internal object RemoteFilterPersistence {
    private const val KEY_FILTER_MODE = "filter_mode"
    private const val KEY_ENABLE_DEDUP = "enable_dedup"
    private const val KEY_ENABLE_PEER = "enable_peer"
    private const val KEY_ENABLE_PACKAGE_GROUP_MAPPING = "enable_package_group_mapping"
    private const val KEY_ENABLE_LOCK_SCREEN_ONLY = "enable_lock_screen_only"

    fun loadScalars(): RemoteFilterScalars =
        RemoteFilterScalars(
            enablePackageGroupMapping = AppPreferences.get(prefBoolean(KEY_ENABLE_PACKAGE_GROUP_MAPPING, PrefNamespace.FILTER), true),
            filterMode = AppPreferences.get(prefString(KEY_FILTER_MODE, PrefNamespace.FILTER), RemoteFilterConfigCodec.MODE_NONE),
            enableDedup = AppPreferences.get(prefBoolean(KEY_ENABLE_DEDUP, PrefNamespace.FILTER), true),
            enablePeerMode = AppPreferences.get(prefBoolean(KEY_ENABLE_PEER, PrefNamespace.FILTER), false),
            enableLockScreenOnly = AppPreferences.get(prefBoolean(KEY_ENABLE_LOCK_SCREEN_ONLY, PrefNamespace.FILTER), true),
        )

    fun saveScalars(scalars: RemoteFilterScalars) {
        AppPreferences.set(prefBoolean(KEY_ENABLE_PACKAGE_GROUP_MAPPING, PrefNamespace.FILTER), scalars.enablePackageGroupMapping)
        AppPreferences.set(prefString(KEY_FILTER_MODE, PrefNamespace.FILTER), scalars.filterMode)
        AppPreferences.set(prefBoolean(KEY_ENABLE_DEDUP, PrefNamespace.FILTER), scalars.enableDedup)
        AppPreferences.set(prefBoolean(KEY_ENABLE_PEER, PrefNamespace.FILTER), scalars.enablePeerMode)
        AppPreferences.set(prefBoolean(KEY_ENABLE_LOCK_SCREEN_ONLY, PrefNamespace.FILTER), scalars.enableLockScreenOnly)
    }

    suspend fun loadFilterLists(): RemoteFilterLists {
        val repo = DatabaseRepository.getInstance().filterListDao
        val blackRows = repo.getAllBlackList()
        val whiteRows = repo.getAllWhiteList()
        return RemoteFilterLists(
            blackList = blackRows.map { it.packageName to it.keyword.takeIf { k -> k.isNotBlank() } },
            blackListEnabled =
                blackRows
                    .filter { it.enabled }
                    .map { RemoteFilterConfigCodec.serializeFilterEntry(it.packageName, it.keyword) }
                    .toSet(),
            whiteList = whiteRows.map { it.packageName to it.keyword.takeIf { k -> k.isNotBlank() } },
            whiteListEnabled =
                whiteRows
                    .filter { it.enabled }
                    .map { RemoteFilterConfigCodec.serializeFilterEntry(it.packageName, it.keyword) }
                    .toSet(),
        )
    }

    suspend fun saveFilterLists(lists: RemoteFilterLists) {
        val repo = DatabaseRepository.getInstance().filterListDao
        repo.replaceBlackList(
            lists.blackList.map {
                BlackListEntryEntity(
                    packageName = it.first,
                    keyword = it.second ?: "",
                    enabled = lists.blackListEnabled.contains(RemoteFilterConfigCodec.serializeFilterEntry(it.first, it.second)),
                )
            },
        )
        repo.replaceWhiteList(
            lists.whiteList.map {
                WhiteListEntryEntity(
                    packageName = it.first,
                    keyword = it.second ?: "",
                    enabled = lists.whiteListEnabled.contains(RemoteFilterConfigCodec.serializeFilterEntry(it.first, it.second)),
                )
            },
        )
    }

    /**
     * 读取包名等价组。
     *
     * 默认组按 `id` 升序映射到 [defaultGroupCount] 个开关，越界行忽略；自定义组按 `id` 升序取组与启用状态。
     */
    suspend fun loadPackageGroups(defaultGroupCount: Int): RemoteFilterPackageGroups {
        val repo = DatabaseRepository.getInstance().filterListDao
        val groups = repo.getAllPackageGroups()
        val items =
            repo
                .getAllPackageGroupItems()
                .groupBy { it.groupId }
                .mapValues { (_, value) -> value.map { it.packageName } }
        val defaultRows = groups.filter { it.isDefault }.sortedBy { it.id }
        val defaultEnabled = MutableList(defaultGroupCount) { true }
        defaultRows.forEachIndexed { index, group ->
            if (index < defaultEnabled.size) defaultEnabled[index] = group.enabled
        }
        val customRows = groups.filter { !it.isDefault }.sortedBy { it.id }
        return RemoteFilterPackageGroups(
            defaultGroupEnabled = defaultEnabled,
            customPackageGroups = customRows.map { (items[it.id] ?: emptyList()).toMutableList() }.toMutableList(),
            customGroupEnabled = customRows.map { it.enabled }.toMutableList(),
        )
    }

    suspend fun savePackageGroups(
        defaultPackageGroups: List<List<String>>,
        defaultGroupEnabled: List<Boolean>,
        customPackageGroups: List<List<String>>,
        customGroupEnabled: List<Boolean>,
    ) {
        val repo = DatabaseRepository.getInstance().filterListDao
        val groups = mutableListOf<PackageGroupEntity>()
        val itemPackages = mutableListOf<List<String>>()
        defaultPackageGroups.forEachIndexed { index, packages ->
            groups.add(
                PackageGroupEntity(
                    groupName = "默认组" + (index + 1),
                    enabled = defaultGroupEnabled.getOrNull(index) ?: true,
                    isDefault = true,
                ),
            )
            itemPackages.add(packages)
        }
        customPackageGroups.forEachIndexed { index, packages ->
            groups.add(
                PackageGroupEntity(
                    groupName = "自定义组" + (index + 1),
                    enabled = customGroupEnabled.getOrNull(index) ?: true,
                    isDefault = false,
                ),
            )
            itemPackages.add(packages)
        }
        repo.replacePackageGroups(groups, itemPackages)
    }
}
