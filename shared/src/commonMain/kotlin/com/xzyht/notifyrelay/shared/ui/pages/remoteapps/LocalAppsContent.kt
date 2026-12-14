package com.xzyht.notifyrelay.shared.ui.pages.remoteapps

import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.domain.feature.appslist.model.LocalAppInfo
import com.xzyht.notifyrelay.domain.feature.appslist.model.appMatchesQuery
import com.xzyht.notifyrelay.shared.feature.appslist.LocalAppsPortRegistry
import com.xzyht.notifyrelay.shared.feature.appslist.viewmodel.AppsState

/**
 * 本机应用网格。
 *
 * 三类空态与网格参数与远端列表共用，见 [AppsErrorState]、[AppsLoadingState]、[AppsEmptyState]。
 *
 * @param state 应用列表状态。
 * @param onAppClick 单击应用。
 * @param onAppLongClick 长按应用。
 */
@Composable
fun LocalAppsContent(
    state: AppsState<LocalAppInfo>,
    onAppClick: (LocalAppInfo) -> Unit,
    onAppLongClick: (LocalAppInfo) -> Unit,
) {
    val appsPort = LocalAppsPortRegistry.current ?: error("LocalAppsPort 未注册")
    val apps = state.apps.filter { appMatchesQuery(it.appName, it.packageName, state.searchQuery) }
    val iconCache =
        rememberAppsIconCache(apps, { it.packageName }) { packageName ->
            try {
                appsPort.iconFor(packageName)
            } catch (e: Exception) {
                Logger.e("LocalAppsContent", "Failed to load icon for " + packageName, e)
                null
            }
        }

    when {
        state.error != null -> AppsErrorState(state.error)
        state.isLoading -> AppsLoadingState()
        apps.isEmpty() -> AppsEmptyState("暂无应用")
        else ->
            AppsGrid {
                items(apps, key = { it.packageName }) { app ->
                    LocalAppItem(
                        app = app,
                        iconBitmap = iconCache[app.packageName],
                        onClick = { onAppClick(app) },
                        onLongClick = { onAppLongClick(app) },
                    )
                }
            }
    }
}
