package notifyrelay.shared.ui.port

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import notifyrelay.base.log.Logger

/**
 * [FileSharePort] 的公共骨架。
 *
 * 待处理批次、传输列表、确认发送与取消都只有一份实现；
 * 平台侧只注入「如何把清单交给 core」与「设备名怎么查」。
 *
 * @param sendOffer 发起一次发送，返回 core 分配的 xid 或失败原因
 * @param cancelTransfer 取消一笔传输
 * @param deviceNameOf 按 uuid 取对端展示名
 */
abstract class SharedFileSharePort(
    private val sendOffer: (targetUuid: String, kind: String, filesJson: String) -> OfferResult,
    private val cancelTransfer: (xid: UInt) -> Unit,
    private val deviceNameOf: (uuid: String) -> String?,
) : FileSharePort {
    private companion object {
        const val TAG = "FileSharePort"
    }

    /** 一次发起的结果；xid 为 null 时 [errorCode] 说明原因。 */
    data class OfferResult(
        val xid: UInt?,
        val errorCode: String? = null,
        val message: String? = null,
    )

    private val pendingState = MutableStateFlow<PendingShare?>(null)
    override val pending: StateFlow<PendingShare?> = pendingState.asStateFlow()

    private val transferList = TransferListState()
    override val transfers: StateFlow<List<TransferItem>> = transferList.items

    private val sendErrorState = MutableStateFlow<String?>(null)
    override val sendError: StateFlow<String?> = sendErrorState.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val sentSignal = kotlinx.coroutines.flow.MutableStateFlow(0)

    /**
     * 入站传输信号：每次收到对端发来的新批次（offer 已接受）或某笔传输结束时发出。
     *
     * 宿主据此提示用户，进度本身经 [transfers] 观察。
     */
    private val inboundSignal = MutableSharedFlow<TransferItem>(extraBufferCapacity = 8)

    /** 本机发出批次的来源类型；core 的终态事件把 kind 固定写成 `file`，方向与来源都以此为准。 */
    private val outboundKinds = kotlinx.coroutines.flow.MutableStateFlow<Map<UInt, ShareKind>>(emptyMap())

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

    override fun clearSendError() {
        sendErrorState.value = null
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
            val payload = FileTransferEvents.filesJson(share.files)
            val result = sendOffer(targetUuid, FileTransferEvents.coreKindOf(share.kind), payload)
            val xid = result.xid
            if (xid == null) {
                Logger.w(TAG, "文件通道发起失败: " + result.errorCode)
                sendErrorState.value = FileTransferEvents.errorTextOf(result.errorCode ?: "internal")
                return@launch
            }
            // core 的事件不带方向：本机发出批次的 xid 在发起时登记，事件到达时据此判定
            outboundKinds.update { it + (xid to share.kind) }
            sentSignal.value += 1
        }
    }

    override fun cancelTransfer(xid: UInt) = cancelTransfer.invoke(xid)

    /**
     * 写入或覆盖一条传输并返回写入后的条目。
     *
     * 方向按 xid 判定：core 的事件不带方向，本机发出的批次在发起时已登记；
     * 来源类型以 core 事件为准，登记值用于事件缺文件名时的展示兜底。
     * 对端名按 uuid 反查；查不到时保留 uuid，便于按日志定位。
     */
    protected fun upsertTransfer(item: TransferItem): TransferItem {
        val peerName = deviceNameOf(item.peerName) ?: item.peerName
        // 终态与队列事件不带文件名：沿用同一笔传输先前事件给出的名字，避免标题退回类型名
        val existing = transferList.find(item.xid, peerName)
        val resolvedName =
            item.fileName.takeIf { it != FileTransferEvents.labelOf(item.kind) }
                ?: existing?.fileName
                ?: FileTransferEvents.labelOf(item.kind)
        val outboundKind = outboundKinds.value[item.xid]
        val resolved =
            item.copy(
                direction = if (outboundKind != null) TransferDirection.OUTBOUND else item.direction,
                peerName = peerName,
                fileName = resolvedName,
            )
        transferList.upsert(resolved)
        // 终态写入历史：进行中的条目只留在内存列表，库里的每一行都已有结论
        if (resolved.state == TransferState.COMPLETED || resolved.state == TransferState.FAILED) {
            StoredFileTransferHistoryPort.record(resolved)
            outboundKinds.update { it - resolved.xid }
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
