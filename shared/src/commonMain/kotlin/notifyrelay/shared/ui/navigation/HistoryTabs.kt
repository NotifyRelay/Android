package notifyrelay.shared.ui.navigation

import androidx.compose.runtime.mutableStateOf

/**
 * 历史大页的子页签下标与「请求切到某个子页」的共享入口。
 *
 * 分享确认发送与通知点击都要落到「文件传输」子页，但这两个动作发生在导航栈之外
 * （宿主的事件回调里），因此用进程内状态传递：请求方写 [requestedTab]，
 * 历史页在组合期读到后切页并清空请求。
 */
object HistoryTabs {
    /** 通知页签下标。 */
    const val NOTIFICATIONS = 0

    /** 超级岛页签下标。 */
    const val SUPER_ISLAND = 1

    /** 文件传输页签下标。 */
    const val FILE_TRANSFERS = 2

    /** 聊天测试页签下标；仅在开发者选项开启聊天测试页时存在。 */
    const val CHAT_TEST = 3

    /**
     * 待处理的切页请求；null 表示没有请求。
     *
     * 写入方只置值，读取方在一次组合里消费并写回 null，因此重复请求不会互相覆盖丢失。
     */
    val requestedTab = mutableStateOf<Int?>(null)

    /** 请求切到指定子页。 */
    fun request(tab: Int) {
        requestedTab.value = tab
    }
}
