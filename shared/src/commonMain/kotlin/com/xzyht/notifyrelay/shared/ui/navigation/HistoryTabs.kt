package com.xzyht.notifyrelay.shared.ui.navigation

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 历史大页的子页签下标与「请求切到某个子页」的共享入口。
 *
 * 分享确认发送与通知点击都要落到「文件传输」子页，但这两个动作发生在导航栈之外
 * （宿主的事件回调里），因此用宿主持有的状态传递：请求方写 [requestedTab]，
 * 主界面与历史页在组合期读到后切页并清空请求。
 *
 * 归属者是宿主：两端各建一个实例并在组合根经 [LocalHistoryTabRequest] 注入，
 * 不跨进程共享；同一进程内多个请求以最后一次为准。
 */
class HistoryTabRequest {
    /** 待处理的切页请求；null 表示没有请求。 */
    val requestedTab = mutableStateOf<Int?>(null)

    /** 请求切到指定子页。 */
    fun request(tab: Int) {
        requestedTab.value = tab
    }

    /** 取走当前请求；无请求时返回 null。 */
    fun take(): Int? {
        val current = requestedTab.value ?: return null
        requestedTab.value = null
        return current
    }

    companion object {
        /** 通知页签下标。 */
        const val NOTIFICATIONS = 0

        /** 超级岛页签下标。 */
        const val SUPER_ISLAND = 1

        /** 文件传输页签下标。 */
        const val FILE_TRANSFERS = 2

        /** 聊天测试页签下标；仅在开发者选项开启聊天测试页时存在。 */
        const val CHAT_TEST = 3
    }
}

/** 宿主注入的切页请求；未提供时忽略外部切页。 */
val LocalHistoryTabRequest = staticCompositionLocalOf<HistoryTabRequest?> { null }
