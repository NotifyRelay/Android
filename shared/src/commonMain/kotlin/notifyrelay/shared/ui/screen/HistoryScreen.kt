package notifyrelay.shared.ui.screen

import androidx.compose.runtime.Composable
import notifyrelay.shared.ui.common.DebugFlags
import notifyrelay.shared.ui.navigation.HistoryTabRequest
import notifyrelay.shared.ui.navigation.LocalHistoryTabRequest
import notifyrelay.shared.ui.navigation.Navigator
import notifyrelay.shared.ui.pages.history.FileTransferHistoryScreen
import notifyrelay.shared.ui.pages.history.NotificationHistoryScreen
import notifyrelay.shared.ui.pages.history.SuperIslandHistoryScreen

/**
 * 历史页面屏幕。
 *
 * 子页签依次为「通知」「超级岛」「文件传输」；开发者在开发者选项里打开聊天测试后，
 * 末尾再追加「聊天测试」。容器样式见 [TabbedScreen]。
 *
 * @param navigator 当前导航器。
 * @param chatTest 聊天测试子页；仅在开关开启时渲染。
 */
@Composable
fun HistoryScreen(
    navigator: Navigator,
    chatTest: @Composable () -> Unit,
) {
    val chatTestEnabled = DebugFlags.CHAT_TEST_ENABLED.value
    val tabTitles =
        if (chatTestEnabled) {
            listOf("通知", "超级岛", "文件传输", "聊天测试")
        } else {
            listOf("通知", "超级岛", "文件传输")
        }
    val tabRequest = LocalHistoryTabRequest.current

    TabbedScreen(tabTitles, requestedTab = tabRequest?.requestedTab) { page ->
        when (page) {
            HistoryTabRequest.NOTIFICATIONS -> NotificationHistoryScreen()
            HistoryTabRequest.SUPER_ISLAND -> SuperIslandHistoryScreen()
            HistoryTabRequest.FILE_TRANSFERS -> FileTransferHistoryScreen()
            HistoryTabRequest.CHAT_TEST -> chatTest()
        }
    }
}
