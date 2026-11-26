package notifyrelay.shared.ui.port

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * [FileSharePort] 的公共骨架。
 *
 * 待处理分享与传输列表的持有、取消待处理批次、列表写入都只有一份实现；
 * 平台侧只需实现内容准备（[requestShare]、[confirm]）、取消传输、打开下载目录与事件解析。
 */
abstract class SharedFileSharePort : FileSharePort {
    private val pendingState = MutableStateFlow<PendingShare?>(null)
    override val pending: StateFlow<PendingShare?> = pendingState.asStateFlow()

    /** 传输列表；事件解析后经 [upsertTransfer] 写入。 */
    protected val transferList = TransferListState()
    override val transfers: StateFlow<List<TransferItem>> = transferList.items

    override fun cancelPending() {
        pendingState.value = null
    }

    /** 写入或覆盖一条传输并返回写入后的条目。 */
    protected fun upsertTransfer(item: TransferItem): TransferItem {
        transferList.upsert(item)
        return item
    }

    /** 登记一批待发送内容；[files] 为空时不产生待处理项。 */
    protected fun setPending(
        kind: ShareKind,
        files: List<ShareFile>,
    ) {
        if (files.isEmpty()) return
        pendingState.value = PendingShare(kind, files)
    }

    /** 取走待处理批次（确认发送时调用，取走后 [pending] 立即为 null）。 */
    protected fun takePending(): PendingShare? {
        val current = pendingState.value
        pendingState.value = null
        return current
    }
}
