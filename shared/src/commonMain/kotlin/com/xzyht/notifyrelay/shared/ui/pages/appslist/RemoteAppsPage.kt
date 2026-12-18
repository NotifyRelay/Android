package com.xzyht.notifyrelay.shared.ui.pages.appslist

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.shared.feature.appslist.viewmodel.LocalAppsViewModel
import com.xzyht.notifyrelay.shared.feature.appslist.viewmodel.RemoteAppsViewModel
import com.xzyht.notifyrelay.shared.feature.appslist.viewmodel.localAppsViewModel
import com.xzyht.notifyrelay.shared.feature.appslist.viewmodel.remoteAppsViewModel
import com.xzyht.notifyrelay.shared.ui.common.glass.AppTextField
import com.xzyht.notifyrelay.shared.ui.pages.remoteapps.DisplayNavigationBar
import com.xzyht.notifyrelay.shared.ui.pages.remoteapps.LocalAppLaunchPort
import com.xzyht.notifyrelay.shared.ui.pages.remoteapps.LocalAppsContent
import com.xzyht.notifyrelay.shared.ui.pages.remoteapps.LocalDisplayPort
import com.xzyht.notifyrelay.shared.ui.pages.remoteapps.RemoteAppsContent
import com.xzyht.notifyrelay.shared.ui.pages.remoteapps.RemoteAppsMenuHost
import com.xzyht.notifyrelay.shared.ui.pages.remoteapps.rememberRemoteAppsPageState
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Replace
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.LocalContentColor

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
    val searchFieldState = rememberTextFieldState(searchQuery)

    // 输入框的文本回写到视图模型：搜索词是过滤条件的唯一来源
    LaunchedEffect(searchFieldState.text) {
        val newQuery = searchFieldState.text.toString()
        if (newQuery == searchQuery) return@LaunchedEffect
        if (isLocalMode) {
            localViewModel.searchApps(newQuery)
        } else {
            remoteViewModel.searchApps(newQuery)
        }
    }

    val displays = pageState.displays
    var selectedDisplayId by pageState.selectedDisplayId

    LaunchedEffect(isLocalMode, deviceIp, deviceUuid) {
        if (isLocalMode) {
            localViewModel.loadApps()
        } else {
            remoteViewModel.loadApps(deviceUuid)
        }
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
                AppTextField(
                    state = searchFieldState,
                    modifier =
                        Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                    label = "搜索应用",
                )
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
                )
            } else {
                RemoteAppsContent(
                    state = remoteState,
                    onAppClick = { app ->
                        remoteViewModel.openApp(app, useScrcpyStartApp = true)
                    },
                    onAppLongClick = { showMenuForApp = it },
                    onRefresh = { remoteViewModel.refreshApps() },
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
    }

    RemoteAppsMenuHost(
        showMenuForApp = showMenuForApp,
        remoteViewModel = remoteViewModel,
        onDismiss = { showMenuForApp = null },
    )
}
