package com.xzyht.notifyrelay.data.filter

import com.xzyht.notifyrelay.base.config.FilterConfigDefaults
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.data.database.repository.DatabaseRepository
import com.xzyht.notifyrelay.domain.feature.appslist.InstalledPackagesPortRegistry
import com.xzyht.notifyrelay.domain.feature.notification.filter.NativeFilterPort
import com.xzyht.notifyrelay.domain.feature.notification.filter.NativeFilterPortRegistry
import com.xzyht.notifyrelay.domain.feature.notification.filter.RemoteFilterPort
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 远端过滤配置仓库。
 *
 * 承载过滤模式、智能去重、包名等价组与黑白名单的内存状态；标量与名单的持久化映射由
 * [RemoteFilterPersistence] 承担，Rust 配置报文由 [RemoteFilterConfigCodec] 编码。
 * Rust 过滤能力经 [NativeFilterPort] 注入，已安装包集合经 [InstalledPackagesPortRegistry] 注入。
 *
 * 名单类配置（黑白名单、包名组）存独立表，标量配置存 `app_config`。
 */
class RemoteFilterRepository(
    private val nativeFilter: NativeFilterPort? = NativeFilterPortRegistry.current,
    private val installedPackagesProvider: () -> Set<String> = {
        InstalledPackagesPortRegistry.current?.installedPackagesSync() ?: emptySet()
    },
) : RemoteFilterPort {
    private companion object {
        const val TAG = "RemoteFilterConfig"
        const val MODE_NONE = RemoteFilterConfigCodec.MODE_NONE
        const val MODE_BLACK = RemoteFilterConfigCodec.MODE_BLACK
        const val MODE_WHITE = RemoteFilterConfigCodec.MODE_WHITE
    }

    /**
     * 保存串行化互斥锁：多个 UI 回调并发触发保存时排队执行，
     * 避免后触发者先完成、先触发者后完成覆盖回旧状态的竞态。
     */
    private val saveLock = Mutex()

    override var isLoaded: Boolean = false

    override var enablePackageGroupMapping: Boolean = true

    override val defaultPackageGroups: List<List<String>>
        get() = FilterConfigDefaults.defaultPackageGroups

    override var defaultGroupEnabled: List<Boolean> = mutableListOf(true, true, true)

    override var customPackageGroups: List<List<String>> = mutableListOf()

    override var customGroupEnabled: List<Boolean> = mutableListOf()

    override var enableDedup: Boolean = true

    override var filterMode: String = MODE_NONE

    /** 黑名单内容：包名 与 可选文本关键词。 */
    var blackList: List<Pair<String, String?>> = emptyList()

    /** 白名单内容：包名 与 可选文本关键词。 */
    var whiteList: List<Pair<String, String?>> = emptyList()

    /** 黑名单的启用条目（序列化字符串集合，允许禁用单条规则）。 */
    var blackListEnabled: Set<String> = emptySet()

    /** 白名单的启用条目。 */
    var whiteListEnabled: Set<String> = emptySet()

    /** 对等模式（仅本机存在的应用或通用应用）。 */
    override var enablePeerMode: Boolean = false

    override var enableLockScreenOnly: Boolean = true

    override suspend fun load() {
        val scalars = RemoteFilterPersistence.loadScalars()
        enablePackageGroupMapping = scalars.enablePackageGroupMapping
        filterMode = scalars.filterMode
        enableDedup = scalars.enableDedup
        enablePeerMode = scalars.enablePeerMode
        enableLockScreenOnly = scalars.enableLockScreenOnly
        val lists = RemoteFilterPersistence.loadFilterLists()
        blackList = lists.blackList
        blackListEnabled = lists.blackListEnabled
        whiteList = lists.whiteList
        whiteListEnabled = lists.whiteListEnabled
        val groups = RemoteFilterPersistence.loadPackageGroups(defaultPackageGroups.size)
        defaultGroupEnabled = groups.defaultGroupEnabled
        customPackageGroups = groups.customPackageGroups
        customGroupEnabled = groups.customGroupEnabled
        isLoaded = true
    }

    override suspend fun save() {
        // 并发串行化：保证保存按触发顺序完成，最终持久化结果与最新 UI 状态一致
        saveLock.withLock {
            RemoteFilterPersistence.saveScalars(
                RemoteFilterScalars(
                    enablePackageGroupMapping = enablePackageGroupMapping,
                    filterMode = filterMode,
                    enableDedup = enableDedup,
                    enablePeerMode = enablePeerMode,
                    enableLockScreenOnly = enableLockScreenOnly,
                ),
            )
            RemoteFilterPersistence.saveFilterLists(
                RemoteFilterLists(
                    blackList = blackList,
                    blackListEnabled = blackListEnabled,
                    whiteList = whiteList,
                    whiteListEnabled = whiteListEnabled,
                ),
            )
            RemoteFilterPersistence.savePackageGroups(
                defaultPackageGroups = defaultPackageGroups,
                defaultGroupEnabled = defaultGroupEnabled,
                customPackageGroups = customPackageGroups,
                customGroupEnabled = customGroupEnabled,
            )

            // 保存后立即同步到 Rust 侧
            if (nativeFilter?.isReady() == true) {
                if (syncToRust(installedPackagesProvider())) {
                    refreshNotificationGroupPackages()
                } else {
                    Logger.w(TAG, "过滤配置同步到 Rust 失败")
                }
            }
        }
    }

    override fun activeFilterList(): List<Pair<String, String?>> =
        when (filterMode) {
            MODE_BLACK -> blackList
            MODE_WHITE -> whiteList
            else -> emptyList()
        }

    override fun isActiveEntryEnabled(
        packageName: String,
        keyword: String,
    ): Boolean {
        val serialized = serializeFilterEntry(packageName, keyword)
        return when (filterMode) {
            MODE_BLACK -> blackListEnabled.contains(serialized)
            MODE_WHITE -> whiteListEnabled.contains(serialized)
            else -> true
        }
    }

    override suspend fun setEntryEnabled(
        packageName: String,
        keyword: String,
        enabled: Boolean,
    ) {
        val serialized = serializeFilterEntry(packageName, keyword)
        when (filterMode) {
            MODE_BLACK -> blackListEnabled = if (enabled) blackListEnabled + serialized else blackListEnabled - serialized
            MODE_WHITE -> whiteListEnabled = if (enabled) whiteListEnabled + serialized else whiteListEnabled - serialized
        }
        save()
    }

    override suspend fun addEntry(
        packageName: String,
        keyword: String,
    ) {
        val kw = keyword.takeIf { it.isNotBlank() }
        when (filterMode) {
            MODE_BLACK -> {
                blackList = blackList + (packageName to kw)
                blackListEnabled = blackListEnabled + serializeFilterEntry(packageName, kw)
            }
            MODE_WHITE -> {
                whiteList = whiteList + (packageName to kw)
                whiteListEnabled = whiteListEnabled + serializeFilterEntry(packageName, kw)
            }
            else -> return
        }
        save()
    }

    override suspend fun removeEntry(
        packageName: String,
        keyword: String,
    ) {
        val serialized = serializeFilterEntry(packageName, keyword)
        when (filterMode) {
            MODE_BLACK -> {
                blackList = blackList.filterNot { it.first == packageName && (it.second ?: "") == keyword }
                blackListEnabled = blackListEnabled - serialized
            }
            MODE_WHITE -> {
                whiteList = whiteList.filterNot { it.first == packageName && (it.second ?: "") == keyword }
                whiteListEnabled = whiteListEnabled - serialized
            }
        }
        save()
    }

    /** 包名映射；Rust 未就绪或端口缺失时返回原包名（fail-open）。 */
    override fun mapToLocalPackage(
        packageName: String,
        installedPackages: Set<String>,
    ): String {
        val port = nativeFilter ?: return packageName
        if (!port.isReady()) return packageName
        return port.mapLocalPackage(packageName) ?: packageName
    }

    /** 过滤模式判定；Rust 未就绪或端口缺失时放行（fail-open）。 */
    override fun checkFilterAccepted(
        packageName: String,
        title: String,
        text: String,
    ): Boolean {
        val port = nativeFilter ?: return true
        return !port.isReady() || port.checkFilterMode(packageName, packageName, title, text)
    }

    /** 同步成功后按新映射回填通知历史的 groupPackage。 */
    private suspend fun refreshNotificationGroupPackages() {
        runCatching { DatabaseRepository.getInstance().notificationRepository.refreshGroupPackages() }
            .onFailure { Logger.w(TAG, "刷新通知分组键失败", it) }
    }

    /** 把当前配置同步到 Rust Core；成功返回 true。 */
    fun syncToRust(installedPackages: Set<String>): Boolean {
        val port = nativeFilter ?: return false
        return port.setFilterConfig(buildRustConfigJson(installedPackages))
    }

    /**
     * 构建 Rust `setFilterConfig` 所需的 JSON。
     *
     * 字段名、`filterMode` 数值映射与 `pkg|keyword` 序列化均为 Rust 契约，不可改动。
     */
    fun buildRustConfigJson(installedPackages: Set<String>): String {
        val activeEnabled =
            when (filterMode) {
                MODE_BLACK -> blackListEnabled
                MODE_WHITE -> whiteListEnabled
                else -> emptySet()
            }
        return RemoteFilterConfigCodec.buildConfigJson(
            filterMode = filterMode,
            enablePackageGroupMapping = enablePackageGroupMapping,
            enablePeerMode = enablePeerMode,
            defaultPackageGroups = defaultPackageGroups,
            defaultGroupEnabled = defaultGroupEnabled,
            customPackageGroups = customPackageGroups,
            customGroupEnabled = customGroupEnabled,
            activeList = activeFilterList(),
            activeEnabled = activeEnabled,
            installedPackages = installedPackages,
        )
    }

    /** 条目序列化：`包名` 或 `包名|关键词`。 */
    fun serializeFilterEntry(
        packageName: String,
        keyword: String?,
    ): String = RemoteFilterConfigCodec.serializeFilterEntry(packageName, keyword)
}
