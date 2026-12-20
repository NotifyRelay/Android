package com.xzyht.notifyrelay.shared.ui.pages.appslist

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.shared.feature.appslist.viewmodel.LocalAppsViewModel
import com.xzyht.notifyrelay.shared.feature.appslist.viewmodel.RemoteAppsViewModel
import com.xzyht.notifyrelay.shared.feature.appslist.viewmodel.localAppsViewModel
import com.xzyht.notifyrelay.shared.feature.appslist.viewmodel.remoteAppsViewModel
import com.xzyht.notifyrelay.shared.ui.common.glass.AppSearchOverlay
import com.xzyht.notifyrelay.shared.ui.pages.remoteapps.DisplayNavigationBar
import com.xzyht.notifyrelay.shared.ui.pages.remoteapps.LocalAppLaunchPort
import com.xzyht.notifyrelay.shared.ui.pages.remoteapps.LocalAppsContent
import com.xzyht.notifyrelay.shared.ui.pages.remoteapps.LocalDisplayPort
import com.xzyht.notifyrelay.shared.ui.pages.remoteapps.RemoteAppsContent
import com.xzyht.notifyrelay.shared.ui.pages.remoteapps.RemoteAppsMenuHost
import com.xzyht.notifyrelay.shared.ui.pages.remoteapps.rememberRemoteAppsPageState
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Replace
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 本机/远端应用列表页。
 *
 * 顶部搜索条作为全屏玻璃搜索浮层的入口；查询串由 [AppSearchOverlay] 持有，
 * 通过回调同步到当前模式的 ViewModel，网格按 ViewModel 的查询串过滤。
 * 浮层叠在页面内容之上，结果网格与顶部搜索条按同一个查询串过滤。
 */
@Composable
fun RemoteAppsPage(
    deviceUuid: String?,
    deviceIp: String?,
    modifier: Modifier = Modifier,
    remoteViewModel: RemoteAppsViewModel = remoteAppsViewModel(),
    localViewModel: LocalAppsViewModel = localAppsViewModel(),
) {
    val launchPort = LocalAppLaunchPort.current
    val isLocalMode = deviceUuid == null || deviceIp == null

    val remoteState by remoteViewModel.state.collectAsState()
    val localState by localViewModel.state.collectAsState()

    val pageState = rememberRemoteAppsPageState(isLocalMode = isLocalMode, displayPort = LocalDisplayPort.current)
    var showMenuForApp by pageState.showMenuForApp

    val searchQuery = if (isLocalMode) localState.searchQuery else remoteState.searchQuery
    var searchExpanded by remember { mutableStateOf(false) }
    val pageGridState = rememberLazyGridState()
    val searchGridState = rememberLazyGridState()

    val displays = pageState.displays
    var selectedDisplayId by pageState.selectedDisplayId

    LaunchedEffect(isLocalMode, deviceIp, deviceUuid) {
        if (isLocalMode) {
            localViewModel.loadApps()
        } else {
            remoteViewModel.loadApps(deviceUuid)
        }
    }

    val scrollOffset: () -> Float = {
        val firstVisible = searchGridState.firstVisibleItemIndex > 0 || searchGridState.firstVisibleItemScrollOffset > 0
        if (firstVisible) Float.MAX_VALUE else 0f
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(8.dp),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 搜索入口：点击打开全屏玻璃搜索浮层，查询输入在浮层内完成
                Surface(
                    onClick = { searchExpanded = true },
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Symbol(
                            symbol = MiuixIcons.Symbol.Search,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurfaceContainerHigh,
                        )
                        Text(
                            text = "搜索应用",
                            color = MiuixTheme.colorScheme.onSurfaceContainerHigh,
                            style = MiuixTheme.textStyles.main,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
                IconButton(
                    onClick = {
                        if (isLocalMode) {
                            localViewModel.loadApps()
                        } else {
                            remoteViewModel.refreshApps()
                        }
                    },
                    enabled = if (isLocalMode) !localState.isLoading else !remoteState.isLoading,
                ) {
                    if (if (isLocalMode) localState.isLoading else remoteState.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Symbol(
                            symbol = MiuixIcons.Symbol.Replace,
                            contentDescription = "刷新",
                            tint = LocalContentColor.current,
                        )
                    }
                }
            }

            if (isLocalMode) {
                LocalAppsContent(
                    state = localState,
                    onAppClick = { app ->
                        launchPort?.launchLocalApp(app.packageName, selectedDisplayId)
                    },
                    onAppLongClick = { showMenuForApp = it },
                    gridState = pageGridState,
                )
            } else {
                RemoteAppsContent(
                    state = remoteState,
                    onAppClick = { app ->
                        remoteViewModel.openApp(app, useScrcpyStartApp = true)
                    },
                    onAppLongClick = { showMenuForApp = it },
                    onRefresh = { remoteViewModel.refreshApps() },
                    gridState = pageGridState,
                )
            }
        }

        if (isLocalMode && displays.size > 1) {
            DisplayNavigationBar(
                displays = displays,
                selectedDisplayId = selectedDisplayId,
                onDisplaySelected = { selectedDisplayId = it },
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        // 抬到主界面底栏上方：内容仍可延伸到导航栏下方，按钮不被遮挡
                        .padding(bottom = 88.dp),
            )
        }

        AppSearchOverlay(
            expanded = searchExpanded,
            onDismissRequest = { searchExpanded = false },
            label = "搜索应用",
            scrollOffset = scrollOffset,
        ) { query ->
            // 浮层持有查询串：输入变化写回当前模式的 ViewModel，收起时上游清空输入、网格恢复全量
            LaunchedEffect(query) {
                if (query == searchQuery) return@LaunchedEffect
                if (isLocalMode) {
                    localViewModel.searchApps(query)
                } else {
                    remoteViewModel.searchApps(query)
                }
            }
            if (isLocalMode) {
                LocalAppsContent(
                    state = localState,
                    onAppClick = { app ->
                        launchPort?.launchLocalApp(app.packageName, selectedDisplayId)
                    },
                    onAppLongClick = { showMenuForApp = it },
                    modifier = Modifier.fillMaxSize(),
                    gridState = searchGridState,
                    contentPadding = PaddingValues(4.dp, 4.dp, 4.dp, 16.dp),
                )
            } else {
                RemoteAppsContent(
                    state = remoteState,
                    onAppClick = { app ->
                        remoteViewModel.openApp(app, useScrcpyStartApp = true)
                    },
                    onAppLongClick = { showMenuForApp = it },
                    onRefresh = { remoteViewModel.refreshApps() },
                    modifier = Modifier.fillMaxSize(),
                    gridState = searchGridState,
                    contentPadding = PaddingValues(4.dp, 4.dp, 4.dp, 16.dp),
                )
            }
        }
    }

    RemoteAppsMenuHost(
        showMenuForApp = showMenuForApp,
        remoteViewModel = remoteViewModel,
        onDismiss = { showMenuForApp = null },
    )
}
