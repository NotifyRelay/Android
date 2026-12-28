package com.xzyht.notifyrelay.shared.ui.pages.devicelist

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.domain.feature.device.model.SelectedDeviceInfo
import com.xzyht.notifyrelay.shared.feature.device.viewmodel.LocalDevicePortsProvider
import com.xzyht.notifyrelay.shared.feature.notification.viewmodel.RemoteFilterViewModel
import com.xzyht.notifyrelay.shared.ui.navigation.LocalNavigator
import com.xzyht.notifyrelay.shared.ui.navigation.Route
import com.xzyht.notifyrelay.shared.ui.pages.appslist.RemoteAppsPage
import com.xzyht.notifyrelay.shared.ui.pages.settings.TabbedScreen
import top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope

/**
 * 设备互联页面：剪贴板与文件、音乐控制、屏幕镜像、应用列表四个子页。
 *
 * 本页位于 NavDisplay 的路由内容内，读取实时转场状态并下发给子页：
 * 转场进行中设备名滚动与媒体卡标题滚动不激活。
 */
@Composable
fun DeviceForwardScreen(
    filterViewModel: RemoteFilterViewModel,
    clipboardSync: @Composable () -> Unit,
    musicControl: @Composable () -> Unit,
    scrcpyScreen: @Composable (SelectedDeviceInfo?, () -> Unit) -> Unit,
) {
    val navigator = LocalNavigator.current
    val transitionRunning = LocalNavTransitionScope.current.isRunning

    LaunchedEffect(Unit) {
        if (!filterViewModel.isConfigLoaded()) {
            filterViewModel.ensureLoaded()
        }
    }

    val tabTitles = listOf("剪贴板与文件", "音乐控制", "屏幕镜像", "应用列表")

    val provider = LocalDevicePortsProvider.current ?: error("LocalDevicePortsProvider 未提供")
    val deviceManager = remember(provider) { provider.admin() }
    val selectedDeviceState = GlobalSelectedDeviceHolder.current()
    val selectedDevice = selectedDeviceState.value

    val selectedDeviceInfo =
        selectedDevice?.let {
            val authInfo = deviceManager.getAuthenticatedDevices()[it.uuid]
            SelectedDeviceInfo(
                displayName = it.displayName,
                ip = it.ip,
                deviceType = authInfo?.deviceType,
            )
        }
    val audioSpecialMode = LocalAudioDeviceListSpecialMode.current
    DisposableEffect(Unit) {
        onDispose { audioSpecialMode.value = false }
    }

    // 每页内容各自套一层内边距与左上对齐：页签容器不假设内容的布局。
    CompositionLocalProvider(LocalNavTransitionRunning provides transitionRunning) {
        TabbedScreen(
            tabTitles,
            onCurrentPageChange = { page -> audioSpecialMode.value = page == 1 },
        ) { page ->
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                contentAlignment = Alignment.TopStart,
            ) {
                when (page) {
                    0 -> clipboardSync()
                    1 -> musicControl()
                    2 -> scrcpyScreen(selectedDeviceInfo) { navigator.push(Route.ScrcpyAdvanced) }
                    3 ->
                        RemoteAppsPage(
                            deviceUuid = selectedDevice?.uuid,
                            deviceIp = selectedDeviceInfo?.ip,
                        )
                }
            }
        }
    }
}
