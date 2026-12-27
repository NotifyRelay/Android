package com.xzyht.notifyrelay.desktop.platform

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.util.findLanIpv4
import com.xzyht.notifyrelay.core.MiPlayAudioPortBase
import com.xzyht.notifyrelay.core.NativeCore
import com.xzyht.notifyrelay.core.ffi.MiPlayReceiverConfig
import com.xzyht.notifyrelay.core.setMiPlayReceiverEnabled
import com.xzyht.notifyrelay.desktop.device.MachineName
import com.xzyht.notifyrelay.desktop.platform.media.DesktopPcmCapture
import com.xzyht.notifyrelay.desktop.platform.media.DesktopSystemMediaControl
import com.xzyht.notifyrelay.desktop.platform.window.DesktopToastHost
import com.xzyht.notifyrelay.domain.feature.media.MiPlayDeviceInfo
import com.xzyht.notifyrelay.domain.feature.media.MiPlayPhase
import com.xzyht.notifyrelay.domain.feature.media.MiPlayProtocol
import com.xzyht.notifyrelay.domain.feature.media.MiPlayState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import com.xzyht.notifyrelay.core.ffi.MiPlayPhase as FfiMiPlayPhase

/** 桌面端 MiPlay 音频端口。 */
class DesktopMiPlayAudioPort : MiPlayAudioPortBase() {
    private val osName = System.getProperty("os.name").orEmpty().lowercase()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    override val canSend: Boolean = osName.contains("win")
    override val canReceive: Boolean = osName.contains("win") || osName.contains("mac")
    override var onRequestMediaProjection: (() -> Unit)? = null

    private val sending = AtomicBoolean(false)
    private val receiving = AtomicBoolean(false)
    private val pcmChunks = AtomicLong(0)
    private val pcmBytes = AtomicLong(0)
    private val pcmAudibleChunks = AtomicLong(0)

    init {
        refreshState()
        observeMiPlayEvents(scope)
        restoreMiPlayReceiverWhenIdle(scope) { !sending.get() && !receiving.get() }
    }

    protected override fun refreshState(): MiPlayState =
        stateHolder.refresh { state ->
            DesktopSystemMediaControl.onMiyplayReceiverChanged(state.receiver, state.phase)
        }

    override fun startDiscovery() {
        if (!canSend) return
        stateHolder.clearError()
        val failure = NativeCore.miplayStartDiscovery()
        if (failure != null) reportFailure(failure) else refreshState()
    }

    override fun stopDiscovery() {
        NativeCore.miplayStopDiscovery()
        refreshState()
    }

    override fun startSend(device: MiPlayDeviceInfo): String? {
        if (!canSend) return reject("当前平台不支持 MiPlay 投送")
        if (sending.get() || receiving.get()) return reject("已有 MiPlay 音频会话在进行中")
        stateHolder.clearError()
        if (conflictsWithBluetooth(device)) {
            val name = device.name.ifBlank { "该音箱" }
            return reject(
                "“" + name + "”已通过蓝牙连接本机，蓝牙连接期间 MiPlay 投送会在播放时断开。请先断开这台音箱的蓝牙连接后再投送。",
            )
        }
        sending.set(true)
        val failure = NativeCore.miplaySendStartTarget(device)
        if (failure != null) {
            sending.set(false)
            reportFailure(failure)
            return failure.message
        }
        val rate = AtomicInteger(48000)
        val channels = AtomicInteger(2)
        val formatReady = AtomicBoolean(false)
        val pushFailureLogged = AtomicBoolean(false)
        pcmChunks.set(0)
        pcmBytes.set(0)
        pcmAudibleChunks.set(0)
        val started =
            DesktopPcmCapture.start { pcm ->
                pcmChunks.incrementAndGet()
                pcmBytes.addAndGet(pcm.size.toLong())
                if (pcm.any { it != 0.toByte() }) pcmAudibleChunks.incrementAndGet()
                if (formatReady.get() && NativeCore.miplaySnapshot()?.phase == FfiMiPlayPhase.STREAMING) {
                    val failure = NativeCore.miplaySendPushPcm(rate.get(), channels.get(), pcm)
                    if (failure != null && pushFailureLogged.compareAndSet(false, true)) {
                        Logger.w(TAG, "PCM 写入失败: code=${failure.code} message=${failure.message}")
                    }
                }
            }
        if (!started) {
            sending.set(false)
            NativeCore.miplaySendStop()
            refreshState()
            return reject("采集本机声音失败，请确认系统输出设备可用")
        }
        val pair = DesktopPcmCapture.format()
        if (pair.first > 0 && pair.second > 0) {
            rate.set(pair.first)
            channels.set(pair.second)
        }
        formatReady.set(true)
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

    override fun startReceive(): String? = startReceiveInternal(notify = true)

    override fun startReceiveInternal(notify: Boolean): String? {
        if (!canReceive) return reject("当前平台不支持 MiPlay 接收端", notify)
        if (sending.get() || receiving.get()) return reject("已有 MiPlay 音频会话在进行中", notify)
        stateHolder.clearError()
        NativeCore.miplayStopDiscovery()
        val lan = findLanIpv4() ?: return reject("未找到可用的局域网 IPv4 网络", notify)
        val config =
            MiPlayReceiverConfig(
                name = MachineName.resolve(),
                localIp = lan.address,
                interfaceName = lan.interfaceName,
                outputDevice = null,
            )
        val failure = NativeCore.miplayReceiveStart(config)
        if (failure != null) {
            reportFailure(failure, notify)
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

    override fun cleanupMediaProjection() = Unit

    override fun handleTerminalState(state: MiPlayState) {
        if (sending.get() && (state.phase == MiPlayPhase.IDLE || state.phase == MiPlayPhase.ERROR || state.phase == MiPlayPhase.STOPPING)) {
            Logger.d(
                TAG,
                "采集统计: chunks=${pcmChunks.get()} bytes=${pcmBytes.get()} audible=${pcmAudibleChunks.get()}",
            )
            sending.set(false)
            DesktopPcmCapture.stop()
        }
        if (receiving.get() && (state.phase == MiPlayPhase.IDLE || state.phase == MiPlayPhase.ERROR || state.phase == MiPlayPhase.STOPPING)) {
            receiving.set(false)
            setMiPlayReceiverEnabled(false)
        }
    }

    private fun conflictsWithBluetooth(device: MiPlayDeviceInfo): Boolean {
        if (device.protocol != MiPlayProtocol.MIPLAY && device.protocol != MiPlayProtocol.MI_CONNECT) return false
        return BluetoothSpeakerMatch.matches(device.name, WinBridgeNative.connectedBluetoothDeviceNames())
    }

    override fun showError(message: String) {
        if (message.isBlank()) return
        DesktopToastHost.show(message, DesktopToastHost.Duration.LONG)
    }

    private companion object {
        const val TAG = "DesktopMiPlay"
    }
}
