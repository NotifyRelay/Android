package com.xzyht.notifyrelay.shared.platform.port.file

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 传输列表的持有者。
 *
 * core 的 `on_file_event` 数据 JSON 由平台侧解析后经 [upsert] 写入；
 * 同一 (xid, 对端) 的后续事件覆盖前一条，新条目置顶，列表上限 [MAX_ITEMS]。
 */
class TransferListState {
    private companion object {
        const val MAX_ITEMS = 50
    }

    private val state = MutableStateFlow<List<TransferItem>>(emptyList())

    /** 只读列表。 */
    val items: StateFlow<List<TransferItem>> = state.asStateFlow()

    /** 写入或覆盖一条传输。 */
    fun upsert(item: TransferItem) {
        val current = state.value
        val index = current.indexOfFirst { it.xid == item.xid && it.peerName == item.peerName }
        state.value =
            if (index >= 0) {
                current.toMutableList().also { it[index] = item }
            } else {
                (listOf(item) + current).take(MAX_ITEMS)
            }
    }

    /** 按 (xid, 对端) 找现有条目；不存在返回 null。 */
    fun find(
        xid: UInt,
        peerName: String,
    ): TransferItem? = state.value.firstOrNull { it.xid == xid && it.peerName == peerName }

    /** 清空。 */
    fun clear() {
        state.value = emptyList()
    }
}
