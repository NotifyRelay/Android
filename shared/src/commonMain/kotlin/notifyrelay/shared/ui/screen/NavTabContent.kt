package notifyrelay.shared.ui.screen

import androidx.compose.runtime.Composable
import notifyrelay.shared.ui.navigation.Navigator
import notifyrelay.shared.ui.screen.devicelist.DeviceListScreenContent
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 设备列表页签内容。
 *
 * 两端的渲染参数与来源完全一致，差异只在于宿主何时取到 [DeviceListContentArgs]；
 * 取值仍由各自的导航图负责，这里只负责把参数展开成页面。
 *
 * @param args 设备列表的渲染参数。
 * @param onSelectDevice 选中设备的回调；桌面端在此额外同步全局选中态并切页。
 */
@Composable
fun DeviceListTabContent(
    args: DeviceListContentArgs,
    onSelectDevice: (notifyrelay.domain.feature.device.model.DeviceInfo?) -> Unit = args.onSelectDevice,
) {
    DeviceListScreenContent(
        isLandscape = args.isLandscape,
        discoveryEnabled = args.discoveryEnabled,
        onDiscoveryChange = args.onDiscoveryChange,
        allDevices = args.allDevices,
        authedDeviceUuids = args.authedDeviceUuids,
        deviceStates = args.deviceStates,
        unauthedDevices = args.unauthedDevices,
        selectedDevice = args.selectedDevice,
        onSelectDevice = onSelectDevice,
        onRequestDelete = args.onRequestDelete,
        onShowRejectedDialog = args.onShowRejectedDialog,
        localBatteryLevel = args.localBatteryLevel,
        colorScheme = MiuixTheme.colorScheme,
        textStyles = MiuixTheme.textStyles,
    )
}

/**
 * 历史页签内容：通知、超级岛、文件传输三个子页，聊天测试开启时追加第四个。
 *
 * 前三个子页两端同源；聊天测试依赖平台的消息发送能力，由调用方注入。
 * 外部切页请求经 [notifyrelay.shared.ui.navigation.LocalHistoryTabRequest] 由宿主提供。
 *
 * @param navigator 当前导航器。
 * @param chatTest 聊天测试子页。
 */
@Composable
fun HistoryTabContent(
    navigator: Navigator,
    chatTest: @Composable () -> Unit,
) {
    HistoryScreen(navigator, chatTest = chatTest)
}
