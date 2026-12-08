package com.xzyht.notifyrelay.shared.feature.notification.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 与端口字段联动的可观察状态。
 *
 * 过滤设置页的每个开关都是「读端口初值 + 写时同时更新本地与端口」，远端过滤还多一步
 * 异步落盘。这段模板在本地与远端两个承载里各写了数遍，收敛到这里后每个开关只剩一行声明。
 *
 * [afterWrite] 在写端口之后调用，用于远端过滤的异步保存；本地过滤不需要，传默认空实现。
 *
 * @param read 读取端口的当前值，构造时取一次作为初始值。
 * @param write 把新值写回端口。
 * @param afterWrite 写回端口之后的附加动作，默认不做。
 */
class PortBackedState<T>(
    read: () -> T,
    private val write: (T) -> Unit,
    private val afterWrite: (T) -> Unit = {},
) {
    /** 当前值；变化会触发组合重组。 */
    var value: T by mutableStateOf(read())
        private set

    /** 更新本地值与端口；[afterWrite] 随后执行。 */
    fun update(next: T) {
        value = next
        write(next)
        afterWrite(next)
    }

    /** 只更新本地值，不写端口。用于「端口是数据源，本地跟随刷新」的同步场景。 */
    fun refresh(next: T) {
        value = next
    }
}
