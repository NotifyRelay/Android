package com.xzyht.notifyrelay.core

import com.xzyht.notifyrelay.domain.feature.media.EMPTY_MIPLAY_STATE
import com.xzyht.notifyrelay.domain.feature.media.MiPlayState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 平台端口共用的 MiPlay 状态快照持有者。 */
class MiPlayStateHolder {
    private val mutable = MutableStateFlow(EMPTY_MIPLAY_STATE)
    val updates: StateFlow<MiPlayState> = mutable.asStateFlow()
    private var localErrorCode: String? = null
    private var localErrorMessage: String? = null

    fun snapshot(): MiPlayState = mutable.value

    fun updateError(
        code: String?,
        message: String?,
    ) {
        localErrorCode = code
        localErrorMessage = message
        mutable.value = mutable.value.copy(lastErrorCode = code, lastErrorMessage = message)
    }

    /** 清除本地操作错误；下一次操作开始时调用。 */
    fun clearError() {
        localErrorCode = null
        localErrorMessage = null
    }

    fun refresh(onState: (MiPlayState) -> Unit = {}): MiPlayState {
        val native = NativeCore.miplaySnapshot()?.toDomainState() ?: EMPTY_MIPLAY_STATE
        val state =
            if (native.lastErrorCode != null) {
                clearError()
                native
            } else {
                native.copy(lastErrorCode = localErrorCode, lastErrorMessage = localErrorMessage)
            }
        mutable.value = state
        onState(state)
        return state
    }
}
