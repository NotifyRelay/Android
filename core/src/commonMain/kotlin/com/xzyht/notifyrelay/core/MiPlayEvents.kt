package com.xzyht.notifyrelay.core

import com.xzyht.notifyrelay.core.ffi.MiPlayEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** core 的 MiPlay 事件广播；平台端口订阅后刷新自身状态。 */
object MiPlayEvents {
    private val _events = MutableSharedFlow<MiPlayEvent>(extraBufferCapacity = 32)

    /** 事件流。 */
    val events = _events.asSharedFlow()

    internal fun emit(event: MiPlayEvent) {
        _events.tryEmit(event)
    }
}
