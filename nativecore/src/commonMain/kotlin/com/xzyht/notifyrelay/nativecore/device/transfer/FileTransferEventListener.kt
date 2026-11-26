package com.xzyht.notifyrelay.nativecore.device.transfer

/**
 * 文件通道事件监听。
 *
 * core 在 OFFER 到达、传输进度、完成、失败与取消时回调；
 * 事件字符串与数据 JSON 的字段契约见 `NativeCore.fileSendOffer` 与 core 的 `file_transfer` 模块。
 */
interface FileTransferEventListener {
    /** @param deviceUuid 对端设备 uuid @param event 事件名 @param data 事件 JSON */
    fun onFileEvent(
        deviceUuid: String,
        event: String,
        data: String,
    )
}

/** [FileTransferEventListener] 的注册点。 */
object FileTransferEventListenerRegistry {
    @Volatile
    var current: FileTransferEventListener? = null
        private set

    fun install(listener: FileTransferEventListener) {
        current = listener
    }
}
