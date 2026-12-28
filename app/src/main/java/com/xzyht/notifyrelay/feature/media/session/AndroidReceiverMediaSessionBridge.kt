package com.xzyht.notifyrelay.feature.media.session

import com.xzyht.notifyrelay.domain.feature.media.MediaSessionSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 安卓端接收端媒体会话桥：由 MiPlay 端口发布，供媒体端口与状态上报共同读取。 */
internal object AndroidReceiverMediaSessionBridge {
    private val _session = MutableStateFlow<MediaSessionSnapshot?>(null)
    val session: StateFlow<MediaSessionSnapshot?> = _session.asStateFlow()

    fun publish(snapshot: MediaSessionSnapshot?) {
        _session.value = snapshot
    }
}
