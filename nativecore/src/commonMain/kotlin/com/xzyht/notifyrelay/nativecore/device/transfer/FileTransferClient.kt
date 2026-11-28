package com.xzyht.notifyrelay.nativecore.device.transfer

import com.xzyht.notifyrelay.core.ffi.FileMeta
import com.xzyht.notifyrelay.nativecore.NativeCore

/**
 * 文件通道的调用入口。
 *
 * 两端只需要「发起一次发送」与「取消一笔传输」两个动作，
 * 调用与失败判定都收在此处，避免各平台重复实现。
 */
object FileTransferClient {
    /**
     * 一次发起的结果。
     *
     * @param xid 传输 id；失败时为 null
     * @param errorCode core 给出的失败原因码；未就绪时由本层给出
     * @param message core 给出的失败描述；成功时为 null
     */
    data class SendResult(
        val xid: UInt?,
        val errorCode: String?,
        val message: String?,
    ) {
        /** 是否已发起。 */
        val ok: Boolean get() = xid != null
    }

    /**
     * 发起一次发送。
     *
     * core 会阻塞到对端确认（或被拒/超时）后才返回，因此本调用耗时取决于对端响应，
     * 调用方必须在非主线程上调用。
     */
    fun sendOffer(
        targetUuid: String,
        kind: String,
        files: List<FileMeta>,
    ): SendResult {
        val result =
            runCatching { NativeCore.fileSendOffer(targetUuid, kind, files) }
                .getOrNull()
                ?: return SendResult(null, "core_unavailable", "核心未就绪")
        if (!result.ok) {
            return SendResult(
                xid = null,
                errorCode = result.errorCode ?: "internal",
                message = result.message,
            )
        }
        return SendResult(result.xid, null, null)
    }

    /** 取消一笔传输。 */
    fun cancel(xid: UInt) {
        NativeCore.fileCancel(xid)
    }
}
