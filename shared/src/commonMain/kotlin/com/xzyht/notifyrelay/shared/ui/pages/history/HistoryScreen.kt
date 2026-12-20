package com.xzyht.notifyrelay.shared.ui.pages.history

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.xzyht.notifyrelay.shared.ui.common.runtime.DebugFlags
import com.xzyht.notifyrelay.shared.ui.navigation.HistoryTabRequest
import com.xzyht.notifyrelay.shared.ui.navigation.LocalHistoryTabRequest
import com.xzyht.notifyrelay.shared.ui.navigation.Navigator
import com.xzyht.notifyrelay.shared.ui.pages.settings.TabbedScreen
import top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope

/**
 * 历史页面屏幕。
 *
 * 子页签依次为「通知」「超级岛」「文件传输」；开发者在开发者选项里打开聊天测试后，
 * 末尾再追加「聊天测试」。容器样式见 [TabbedScreen]。
 *
 * 本页位于 NavDisplay 的路由内容内，读取实时转场状态并下发给历史卡片：
 * 转场进行中卡片的文字滚动不激活。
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
    val transitionRunning = LocalNavTransitionScope.current.isRunning

    CompositionLocalProvider(LocalHistoryCardTransitionRunning provides transitionRunning) {
        TabbedScreen(tabTitles, requestedTab = tabRequest?.requestedTab) { page ->
            when (page) {
                HistoryTabRequest.NOTIFICATIONS -> NotificationHistoryScreen()
                HistoryTabRequest.SUPER_ISLAND -> SuperIslandHistoryScreen()
                HistoryTabRequest.FILE_TRANSFERS -> FileTransferHistoryScreen()
                HistoryTabRequest.CHAT_TEST -> chatTest()
            }
        }
    }
}
