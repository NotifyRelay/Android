package com.xzyht.notifyrelay.domain.feature.notification.history

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 历史端口共用的变化信号。
 *
 * 删除、清空与外部写入都通过 [bumpHistoryChanged] 推送刷新，界面据此重建分页流；
 * 四个平台端口的信号字段与自增逻辑相同，故收在本组件中单一实现。
 */
abstract class HistoryChangeSignal {
    private val state = MutableStateFlow(0L)

    /** 历史变化信号。 */
    val historyChanged: StateFlow<Long> = state

    /** 推送一次历史变化。 */
    fun notifyHistoryChanged() {
        state.value = state.value + 1
    }

    /** 历史变化后刷新信号；别名 [notifyHistoryChanged]，供删除与清空路径表达意图。 */
    protected fun bumpHistoryChanged() = notifyHistoryChanged()
}
