package com.xzyht.notifyrelay.core

import com.xzyht.notifyrelay.core.ffi.MiPlayFailure
import com.xzyht.notifyrelay.domain.feature.media.MiPlayAudioPort
import com.xzyht.notifyrelay.domain.feature.media.MiPlayControlAction
import com.xzyht.notifyrelay.domain.feature.media.MiPlayState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** 平台 MiPlay 端口共用的状态、接收控制与错误提示。 */
abstract class MiPlayAudioPortBase : MiPlayAudioPort {
    protected val stateHolder = MiPlayStateHolder()
    override val updates: StateFlow<MiPlayState> = stateHolder.updates

    override fun snapshot(): MiPlayState = stateHolder.snapshot()

    override fun refresh() {
        refreshState()
    }

    protected open fun refreshState(): MiPlayState = stateHolder.refresh()

    override fun control(
        action: MiPlayControlAction,
        positionMs: Long,
    ): String? {
        val failure = NativeCore.miplayReceiveAction(action.toFfi(), positionMs)
        if (failure != null) {
            reportFailure(failure)
            return failure.message
        }
        refreshState()
        return null
    }

    override fun setReceiveVolume(percent: Int): String? {
        if (percent !in 0..100) return reject("音量超出范围")
        val failure = NativeCore.miplayReceiveSetVolume(percent)
        if (failure != null) {
            reportFailure(failure)
            return failure.message
        }
        refreshState()
        return null
    }

    override fun suspendOutput() {
        NativeCore.miplayReceiveSuspendOutput()
        refreshState()
    }

    override fun resumeOutput() {
        NativeCore.miplayReceiveResumeOutput()
        refreshState()
    }

    /** 订阅原生事件并刷新状态或处理展示。 */
    protected fun observeMiPlayEvents(scope: CoroutineScope) {
        scope.launch {
            MiPlayEvents.events.collect { event ->
                event.error?.let { failure ->
                    showError(failure.message)
                }
                val state = refreshState()
                handleTerminalState(state)
            }
        }
    }

    /** 在空闲且偏好开启时恢复接收端，启动过程不弹出错误。 */
    protected fun restoreMiPlayReceiverWhenIdle(
        scope: CoroutineScope,
        canStart: () -> Boolean,
    ) {
        scope.launch {
            restoreMiPlayReceiver(
                canStart = canStart,
                start = { startReceiveInternal(notify = false) == null },
            )
        }
    }

    protected fun reject(
        message: String,
        notify: Boolean = true,
    ): String {
        if (notify) showError(message)
        return message
    }

    protected fun reportFailure(
        failure: MiPlayFailure,
        notify: Boolean = true,
    ): String {
        stateHolder.updateError(failure.code, failure.message)
        if (notify) showError(failure.message)
        return failure.message
    }

    protected abstract fun handleTerminalState(state: MiPlayState)

    protected abstract fun startReceiveInternal(notify: Boolean): String?

    protected abstract fun showError(message: String)
}
