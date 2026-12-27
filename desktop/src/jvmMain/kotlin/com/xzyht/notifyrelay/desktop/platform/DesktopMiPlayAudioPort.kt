package com.xzyht.notifyrelay.desktop.platform

import com.xzyht.notifyrelay.base.util.findLanIpv4
import com.xzyht.notifyrelay.core.MiPlayEvents
import com.xzyht.notifyrelay.core.MiPlayStateHolder
import com.xzyht.notifyrelay.core.NativeCore
import com.xzyht.notifyrelay.core.ffi.MiPlayReceiverConfig
import com.xzyht.notifyrelay.core.restoreMiPlayReceiver
import com.xzyht.notifyrelay.core.setMiPlayReceiverEnabled
import com.xzyht.notifyrelay.core.toFfi
import com.xzyht.notifyrelay.desktop.device.MachineName
import com.xzyht.notifyrelay.desktop.platform.media.DesktopPcmCapture
import com.xzyht.notifyrelay.desktop.platform.media.DesktopSystemMediaControl
import com.xzyht.notifyrelay.domain.feature.media.MiPlayAudioPort
import com.xzyht.notifyrelay.domain.feature.media.MiPlayControlAction
import com.xzyht.notifyrelay.domain.feature.media.MiPlayDeviceInfo
import com.xzyht.notifyrelay.domain.feature.media.MiPlayPhase
import com.xzyht.notifyrelay.domain.feature.media.MiPlayState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import com.xzyht.notifyrelay.core.ffi.MiPlayPhase as FfiMiPlayPhase

/** 桌面端 MiPlay 音频端口。 */
class DesktopMiPlayAudioPort : MiPlayAudioPort {
    private val osName = System.getProperty("os.name").orEmpty().lowercase()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val stateHolder = MiPlayStateHolder()
    override val updates: StateFlow<MiPlayState> = stateHolder.updates
    override val canSend: Boolean = osName.contains("win")
    override val canReceive: Boolean = osName.contains("win") || osName.contains("mac")
    override var onRequestMediaProjection: (() -> Unit)? = null

    private val sending = AtomicBoolean(false)
    private val receiving = AtomicBoolean(false)

    init {
        refreshState()
        scope.launch {
            MiPlayEvents.events.collect {
                val state = refreshState()
                handleTerminalState(state)
            }
        }
        scope.launch {
            restoreMiPlayReceiver(
                canStart = { !sending.get() && !receiving.get() },
                start = { startReceive() == null },
            )
        }
    }

    override fun snapshot(): MiPlayState = stateHolder.snapshot()

    override fun refresh() {
        refreshState()
    }

    private fun refreshState(): MiPlayState =
        stateHolder.refresh { state ->
            DesktopSystemMediaControl.onMiyplayReceiverChanged(state.receiver, state.phase)
        }

    override fun startDiscovery() {
        if (!canSend) return
        val failure = NativeCore.miplayStartDiscovery()
        if (failure != null) reportFailure(failure.message) else refreshState()
    }

    override fun stopDiscovery() {
        NativeCore.miplayStopDiscovery()
        refreshState()
    }

    override fun startSend(device: MiPlayDeviceInfo): String? {
        if (!canSend) return "当前平台不支持 MiPlay 投送"
        if (sending.get() || receiving.get()) return "已有 MiPlay 音频会话在进行中"
        val failure = NativeCore.miplaySendStartTarget(device)
        if (failure != null) {
            reportFailure(failure.message)
            return failure.message
        }
        val rate = AtomicInteger(48000)
        val channels = AtomicInteger(2)
        val formatReady = AtomicBoolean(false)
        val started =
            DesktopPcmCapture.start { pcm ->
                if (formatReady.get() && NativeCore.miplaySnapshot()?.phase == FfiMiPlayPhase.STREAMING) {
                    NativeCore.miplaySendPushPcm(rate.get(), channels.get(), pcm)
                }
            }
        if (!started) {
            NativeCore.miplaySendStop()
            refreshState()
            return "采集本机声音失败，请确认系统输出设备可用"
        }
        val pair = DesktopPcmCapture.format()
        if (pair.first > 0 && pair.second > 0) {
            rate.set(pair.first)
            channels.set(pair.second)
        }
        formatReady.set(true)
        sending.set(true)
        refreshState()
        return null
    }

    override fun startPendingSend() = Unit

    override fun stopSendCapture() {
        DesktopPcmCapture.stop()
    }

    override fun stopSend() {
        val wasSending = sending.getAndSet(false)
        DesktopPcmCapture.stop()
        if (wasSending) NativeCore.miplaySendStop()
        refreshState()
    }

    override fun startReceive(): String? {
        if (!canReceive) return "当前平台不支持 MiPlay 接收端"
        if (sending.get() || receiving.get()) return "已有 MiPlay 音频会话在进行中"
        NativeCore.miplayStopDiscovery()
        val lan = findLanIpv4() ?: return "未找到可用的局域网 IPv4 网络"
        val config =
            MiPlayReceiverConfig(
                name = MachineName.resolve(),
                localIp = lan.address,
                interfaceName = lan.interfaceName,
                outputDevice = null,
            )
        val failure = NativeCore.miplayReceiveStart(config)
        if (failure != null) {
            reportFailure(failure.message)
            return failure.message
        }
        receiving.set(true)
        setMiPlayReceiverEnabled(true)
        refreshState()
        return null
    }

    override fun stopReceive() {
        setMiPlayReceiverEnabled(false)
        val wasReceiving = receiving.getAndSet(false)
        if (wasReceiving) NativeCore.miplayReceiveStop()
        refreshState()
    }

    override fun control(
        action: MiPlayControlAction,
        positionMs: Long,
    ): String? {
        val failure = NativeCore.miplayReceiveAction(action.toFfi(), positionMs)
        if (failure != null) {
            reportFailure(failure.message)
            return failure.message
        }
        refreshState()
        return null
    }

    override fun setReceiveVolume(percent: Int): String? {
        if (percent !in 0..100) return "音量超出范围"
        val failure = NativeCore.miplayReceiveSetVolume(percent)
        if (failure != null) {
            reportFailure(failure.message)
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

    override fun cleanupMediaProjection() = Unit

    private fun handleTerminalState(state: MiPlayState) {
        if (sending.get() && (state.phase == MiPlayPhase.IDLE || state.phase == MiPlayPhase.ERROR || state.phase == MiPlayPhase.STOPPING)) {
            sending.set(false)
            DesktopPcmCapture.stop()
        }
        if (receiving.get() && (state.phase == MiPlayPhase.IDLE || state.phase == MiPlayPhase.ERROR || state.phase == MiPlayPhase.STOPPING)) {
            receiving.set(false)
            setMiPlayReceiverEnabled(false)
        }
    }

    private fun reportFailure(message: String) {
        stateHolder.updateError("command_failed", message)
    }
}
