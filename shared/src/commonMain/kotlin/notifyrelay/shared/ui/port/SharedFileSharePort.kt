package notifyrelay.shared.ui.port

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import notifyrelay.base.log.Logger

/**
 * [FileSharePort] 的公共骨架。
 *
 * 待处理批次、传输列表、确认发送与取消都只有一份实现；
 * 平台侧只注入「如何把清单交给 core」与「发送失败记什么日志」。
 *
 * @param sendOffer 发起一次发送，返回 core 是否接受
 * @param cancelTransfer 取消一笔传输
 */
abstract class SharedFileSharePort(
    private val sendOffer: (targetUuid: String, kind: String, filesJson: String) -> UInt?,
    private val cancelTransfer: (xid: UInt) -> Unit,
    private val deviceNameOf: (uuid: String) -> String?,
) : FileSharePort {
    private companion object {
        const val TAG = "FileSharePort"
    }

    private val pendingState = MutableStateFlow<PendingShare?>(null)
    override val pending: StateFlow<PendingShare?> = pendingState.asStateFlow()

    private val transferList = TransferListState()
    override val transfers: StateFlow<List<TransferItem>> = transferList.items

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val sentSignal = kotlinx.coroutines.flow.MutableStateFlow(0)

    /**
     * 入站传输信号：每次收到对端发来的新批次（offer 已接受）或某笔传输结束时发出。
     *
     * 宿主据此提示用户，进度本身经 [transfers] 观察。
     */
    private val inboundSignal = kotlinx.coroutines.flow.MutableSharedFlow<TransferItem>(extraBufferCapacity = 8)

    /** 本机发出的传输 xid；事件到达时据此判定方向。 */
    private val outboundXids =
        java.util.concurrent.ConcurrentHashMap
            .newKeySet<UInt>()

    /**
     * 已发起发送的计数；宿主据此进入传输页。
     *
     * 只统计 core 接受的第一帧发送，未接受的不产生跳转。
     */
    override val sentCount: StateFlow<Int> = sentSignal.asStateFlow()

    override val inboundEvents: kotlinx.coroutines.flow.SharedFlow<TransferItem> = inboundSignal.asSharedFlow()

    override fun cancelPending() {
        pendingState.value = null
    }

    override fun requestShare(
        kind: ShareKind,
        files: List<ShareFile>,
    ) {
        if (files.isEmpty()) return
        pendingState.value = PendingShare(kind, files)
    }

    override fun confirm(targetUuid: String) {
        val share = takePending() ?: return
        Logger.i(TAG, "开始发送 " + share.files.size + " 个文件给 " + targetUuid)
        scope.launch {
            val payload =
                runCatching { FileTransferEvents.filesJson(share.files) }
                    .onFailure { Logger.e(TAG, "准备待发送文件失败", it) }
                    .getOrNull() ?: return@launch
            val xid = sendOffer(targetUuid, FileTransferEvents.coreKindOf(share.kind), payload)
            Logger.i(TAG, "文件通道发起结果: xid=" + xid)
            if (xid == null) {
                Logger.w(TAG, "文件通道发起被拒绝或核心未就绪")
                return@launch
            }
            // core 的事件不带方向：本机发出的批次按 xid 记下来，事件到达时据此标出方向
            outboundXids.add(xid)
            sentSignal.value += 1
        }
    }

    override fun cancelTransfer(xid: UInt) = cancelTransfer.invoke(xid)

    /**
     * 写入或覆盖一条传输并返回写入后的条目。
     *
     * 方向按 xid 判定：core 的事件不带方向，本机发出的批次在发起时已登记。
     * 对端名按 uuid 反查；查不到时保留 uuid，便于按日志定位。
     */
    protected fun upsertTransfer(item: TransferItem): TransferItem {
        val peerName = deviceNameOf(item.peerName) ?: item.peerName
        // 终态与队列事件不带文件名：沿用同一笔传输先前事件给出的名字，避免标题退回类型名
        val existing = transferList.find(item.xid, peerName)
        val fileName =
            item.fileName.takeIf { it != FileTransferEvents.labelOf(item.kind) }
                ?: existing?.fileName
                ?: item.fileName
        val resolved =
            item.copy(
                direction = if (item.xid in outboundXids) TransferDirection.OUTBOUND else item.direction,
                peerName = peerName,
                fileName = fileName,
            )
        transferList.upsert(resolved)
        // 终态写入历史：进行中的条目只留在内存列表，库里的每一行都已有结论
        if (resolved.state == TransferState.COMPLETED || resolved.state == TransferState.FAILED) {
            StoredFileTransferHistoryPort.record(resolved.xid.toLong(), resolved)
        }
        // 只对入站批次发信号：出站已有发起方的即时反馈，重复提示会吵
        if (resolved.direction == TransferDirection.INBOUND) inboundSignal.tryEmit(resolved)
        return resolved
    }

    /** 取走待处理批次（确认发送时调用，取走后 [pending] 立即为 null）。 */
    private fun takePending(): PendingShare? {
        val current = pendingState.value
        pendingState.value = null
        return current
    }
}
