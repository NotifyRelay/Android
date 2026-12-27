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

    fun snapshot(): MiPlayState = mutable.value

    fun updateError(
        code: String?,
        message: String?,
    ) {
        mutable.value = mutable.value.copy(lastErrorCode = code, lastErrorMessage = message)
    }

    fun refresh(onState: (MiPlayState) -> Unit = {}): MiPlayState {
        val state = NativeCore.miplaySnapshot()?.toDomainState() ?: EMPTY_MIPLAY_STATE
        mutable.value = state
        onState(state)
        return state
    }
}
