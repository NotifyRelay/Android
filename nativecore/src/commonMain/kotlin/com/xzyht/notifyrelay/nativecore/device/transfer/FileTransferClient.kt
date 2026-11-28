package com.xzyht.notifyrelay.nativecore.device.transfer

import com.xzyht.notifyrelay.nativecore.NativeCore
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

/**
 * 文件通道的调用入口。
 *
 * 两端只需要「发起一次发送」与「取消一笔传输」两个动作，
 * 调用与失败判定都收在此处，避免各平台重复实现。
 */
object FileTransferClient {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * 一次发起的结果。
     *
     * @param xid 传输 id；失败时为 null
     * @param errorCode core 给出的失败原因码；未就绪或回包非法时由本层给出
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
     *
     * @param filesJson `[{"name","path","size","mime"}]`
     */
    fun sendOffer(
        targetUuid: String,
        kind: String,
        filesJson: String,
    ): SendResult {
        val raw =
            runCatching { NativeCore.fileSendOffer(targetUuid, kind, filesJson) }
                .getOrNull()
        if (raw == null) return SendResult(null, "core_unavailable", "核心未就绪")
        val obj = runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
        val accepted = (obj?.get("ok") as? JsonPrimitive)?.booleanOrNull == true
        val xid = (obj?.get("xid") as? JsonPrimitive)?.longOrNull?.toUInt()
        if (!accepted || xid == null) {
            return SendResult(
                xid = null,
                errorCode = (obj?.get("errorCode") as? JsonPrimitive)?.contentOrNull ?: "internal",
                message = (obj?.get("message") as? JsonPrimitive)?.contentOrNull,
            )
        }
        return SendResult(xid, null, null)
    }

    /** 取消一笔传输。 */
    fun cancel(xid: UInt) {
        NativeCore.fileCancel(xid)
    }
}
