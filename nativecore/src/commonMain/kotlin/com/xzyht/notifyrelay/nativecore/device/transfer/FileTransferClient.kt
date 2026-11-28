package com.xzyht.notifyrelay.nativecore.device.transfer

import com.xzyht.notifyrelay.nativecore.NativeCore

/**
 * 文件通道的调用入口。
 *
 * 两端只需要「发起一次发送」与「取消一笔传输」两个动作，
 * 调用与失败判定都收在此处，避免各平台重复实现。
 */
object FileTransferClient {
    /**
     * 发起一次发送。
     *
     * core 会阻塞到对端确认（或被拒/超时）后才返回，因此本调用耗时取决于对端响应。
     *
     * @param filesJson `[{"name","path","size","mime"}]`
     * @return 传输 xid；核心未就绪、core 拒绝或对端未确认时返回 null
     */
    fun sendOffer(
        targetUuid: String,
        kind: String,
        filesJson: String,
    ): UInt? {
        val result = NativeCore.fileSendOffer(targetUuid, kind, filesJson) ?: return null
        if (!result.contains("\"ok\":true")) return null
        return Regex("\"xid\"\\s*:\\s*(\\d+)")
            .find(result)
            ?.groupValues
            ?.get(1)
            ?.toUIntOrNull()
    }

    /** 取消一笔传输。 */
    fun cancel(xid: UInt) {
        NativeCore.fileCancel(xid)
    }
}
