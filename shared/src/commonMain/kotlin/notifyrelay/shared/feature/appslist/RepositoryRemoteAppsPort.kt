package notifyrelay.shared.feature.appslist

import kotlinx.coroutines.flow.StateFlow
import notifyrelay.domain.feature.appslist.RemoteAppsPort

/**
 * 远端应用列表端口中置顶相关成员的实现。
 *
 * 置顶状态两端同源，全部转发给 [RepositoryPinnedAppsPort]；平台实现只补图标更新信号、
 * 列表读取、刷新请求、设备解析与应用启动。
 */
abstract class RepositoryRemoteAppsPort : RemoteAppsPort {
    private val pinned: PinnedAppsPort get() = RepositoryPinnedAppsPort

    override val pinnedApps: StateFlow<Map<String, Set<String>>> get() = pinned.pinnedApps

    override fun loadPinned(deviceUuid: String) = pinned.load(deviceUuid)

    override fun pin(
        deviceUuid: String,
        packageName: String,
    ) = pinned.pin(deviceUuid, packageName)

    override fun unpin(
        deviceUuid: String,
        packageName: String,
    ) = pinned.unpin(deviceUuid, packageName)
}
