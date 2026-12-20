package com.xzyht.notifyrelay.shared.ui.pages.remoteapps

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.domain.feature.appslist.model.RemoteAppInfo
import com.xzyht.notifyrelay.domain.feature.appslist.model.appMatchesQuery
import com.xzyht.notifyrelay.shared.feature.appslist.viewmodel.AppsState
import com.xzyht.notifyrelay.shared.platform.port.system.LocalBitmapPort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 远端应用网格。
 *
 * 三类空态与网格参数与本机列表共用，见 [AppsErrorState]、[AppsLoadingState]、[AppsEmptyState]。
 * 置顶应用单独成段，与其余应用之间用标题与分隔线隔开。
 *
 * @param state 应用列表状态。
 * @param onAppClick 单击应用。
 * @param onAppLongClick 长按应用。
 * @param onRefresh 失败后的重试动作。
 * @param modifier 作用于网格容器。
 * @param gridState 网格滚动状态；调用方需要读取滚动偏移时传入。
 * @param contentPadding 网格内容内边距。
 */
@Composable
fun RemoteAppsContent(
    state: AppsState<RemoteAppInfo>,
    onAppClick: (RemoteAppInfo) -> Unit,
    onAppLongClick: (RemoteAppInfo) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    gridState: LazyGridState = rememberLazyGridState(),
    contentPadding: PaddingValues = AppsGridContentPadding,
) {
    val bitmapPort = LocalBitmapPort.current
    val colorScheme = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles
    val iconCache =
        rememberAppsIconCache(
            state.apps.filter { it.iconBytes != null },
            { it.packageName },
        ) { packageName ->
            val iconBytes = state.apps.firstOrNull { it.packageName == packageName }?.iconBytes ?: return@rememberAppsIconCache null
            withContext(Dispatchers.Default) {
                bitmapPort.decodeByteArray(iconBytes)
            }
        }

    val filteredApps = state.apps.filter { appMatchesQuery(it.appName, it.packageName, state.searchQuery) }
    val pinnedApps = filteredApps.filter { it.isPinned }
    val regularApps = filteredApps.filter { !it.isPinned }

    when {
        state.error != null -> AppsErrorState(state.error, onRetry = onRefresh)
        state.isLoading -> AppsLoadingState("加载中")
        state.isEmpty -> AppsEmptyState("暂无应用数据")
        filteredApps.isEmpty() -> AppsEmptyState("无匹配结果")
        else ->
            AppsGrid(modifier = modifier, state = gridState, contentPadding = contentPadding) {
                if (pinnedApps.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = "置顶应用",
                            style = textStyles.main,
                            color = colorScheme.primary,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                    items(pinnedApps, key = { "pinned_${it.packageName}" }) { app ->
                        AppItem(
                            app = app,
                            iconBitmap = iconCache[app.packageName],
                            onClick = { onAppClick(app) },
                            onLongClick = { onAppLongClick(app) },
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = colorScheme.dividerLine,
                        )
                    }
                }
                if (regularApps.isNotEmpty() && pinnedApps.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = "全部应用",
                            style = textStyles.main,
                            color = colorScheme.onSurfaceSecondary,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                }
                items(regularApps, key = { it.packageName }) { app ->
                    AppItem(
                        app = app,
                        iconBitmap = iconCache[app.packageName],
                        onClick = { onAppClick(app) },
                        onLongClick = { onAppLongClick(app) },
                    )
                }
            }
    }
}
