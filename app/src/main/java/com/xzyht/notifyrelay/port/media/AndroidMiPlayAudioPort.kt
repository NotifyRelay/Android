package com.xzyht.notifyrelay.port.media

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.wifi.WifiManager
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.util.DeviceUtils
import com.xzyht.notifyrelay.base.util.findLanIpv4
import com.xzyht.notifyrelay.core.MiPlayEvents
import com.xzyht.notifyrelay.core.MiPlayStateHolder
import com.xzyht.notifyrelay.core.NativeCore
import com.xzyht.notifyrelay.core.ffi.MiPlayFailure
import com.xzyht.notifyrelay.core.ffi.MiPlayReceiverConfig
import com.xzyht.notifyrelay.core.restoreMiPlayReceiver
import com.xzyht.notifyrelay.core.setMiPlayReceiverEnabled
import com.xzyht.notifyrelay.core.toFfi
import com.xzyht.notifyrelay.domain.feature.media.MiPlayAudioPort
import com.xzyht.notifyrelay.domain.feature.media.MiPlayControlAction
import com.xzyht.notifyrelay.domain.feature.media.MiPlayDeviceInfo
import com.xzyht.notifyrelay.domain.feature.media.MiPlayPhase
import com.xzyht.notifyrelay.domain.feature.media.MiPlayState
import com.xzyht.notifyrelay.feature.media.audio.MiPlayAudioForegroundService
import com.xzyht.notifyrelay.feature.media.audio.MiPlayCapture
import com.xzyht.notifyrelay.feature.media.service.MediaProjectionForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Android 的 MiPlay 音频端口。 */
class AndroidMiPlayAudioPort(
    context: Context,
) : MiPlayAudioPort {
    private enum class Role { SEND, RECEIVE }

    private val context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val stateHolder = MiPlayStateHolder()
    override val updates: StateFlow<MiPlayState> = stateHolder.updates
    override val canSend: Boolean = true
    override val canReceive: Boolean = true
    override var onRequestMediaProjection: (() -> Unit)? = null

    private var activeRole: Role? = null
    private var pendingSendDevice: MiPlayDeviceInfo? = null
    private var capture: MiPlayCapture? = null
    private var stopReceiver: BroadcastReceiver? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private var audioFocusRequest: AudioFocusRequest? = null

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
                canStart = { activeRole == null },
                start = { startReceive() == null },
            )
        }
    }

    override fun snapshot(): MiPlayState = stateHolder.snapshot()

    override fun refresh() {
        refreshState()
    }

    private fun refreshState(): MiPlayState = stateHolder.refresh()

    override fun startDiscovery() {
        if (!canSend) return
        stateHolder.clearError()
        val failure = NativeCore.miplayStartDiscovery()
        if (failure != null) {
            Logger.w(TAG, "MiPlay 发现启动失败: code=${failure.code} message=${failure.message}")
            reportFailure(failure)
        } else {
            refreshState()
        }
    }

    override fun stopDiscovery() {
        NativeCore.miplayStopDiscovery()
        refreshState()
    }

    override fun startSend(device: MiPlayDeviceInfo): String? {
        if (!canSend) return "当前平台不支持 MiPlay 投送"
        if (activeRole != null) return "已有 MiPlay 音频会话在进行中"
        val callback = onRequestMediaProjection ?: return "需要屏幕捕获授权"
        pendingSendDevice = device
        return try {
            callback()
            null
        } catch (error: Exception) {
            pendingSendDevice = null
            Logger.w(TAG, "请求屏幕捕获授权失败: ${error.message}", error)
            "无法请求屏幕捕获授权"
        }
    }

    override fun startPendingSend() {
        val device = pendingSendDevice
        if (device == null) {
            Logger.w(TAG, "屏幕捕获授权返回时没有待投送目标")
            return
        }
        pendingSendDevice = null
        val projection = NativeCore.mediaProjection
        if (projection == null) {
            Logger.w(TAG, "屏幕捕获授权结果缺失")
            return
        }
        stateHolder.clearError()
        val failure = NativeCore.miplaySendStartTarget(device)
        if (failure != null) {
            Logger.w(TAG, "MiPlay 发送启动失败: code=${failure.code} message=${failure.message}")
            reportFailure(failure)
            cleanupMediaProjection()
            return
        }
        activeRole = Role.SEND
        registerStopReceiver()
        val newCapture = MiPlayCapture(context)
        capture = newCapture
        val captureStarted = newCapture.start(projection, SAMPLE_RATE, CHANNELS)
        if (!captureStarted) {
            capture = null
            activeRole = null
            NativeCore.miplaySendStop()
            clearSendResources()
            refreshState()
            return
        }
        try {
            MiPlayAudioForegroundService.start(context, device.name.ifBlank { "MiPlay 设备" }, "send")
        } catch (error: Exception) {
            Logger.w(TAG, "启动 MiPlay 投送前台服务失败: ${error.message}", error)
        }
        refreshState()
    }

    override fun stopSendCapture() {
        capture?.stop()
        capture = null
    }

    override fun stopSend() {
        val hadPending = pendingSendDevice != null
        pendingSendDevice = null
        if (activeRole != Role.SEND) {
            if (hadPending) {
                unregisterStopReceiver()
                MiPlayAudioForegroundService.stop(context)
                cleanupMediaProjection()
            }
            refreshState()
            return
        }
        activeRole = null
        capture?.stop()
        capture = null
        NativeCore.miplaySendStop()
        clearSendResources()
        refreshState()
    }

    private fun clearSendResources() {
        unregisterStopReceiver()
        MiPlayAudioForegroundService.stop(context)
        cleanupMediaProjection()
    }

    override fun startReceive(): String? {
        if (!canReceive) return "当前平台不支持 MiPlay 接收端"
        if (activeRole != null) return "已有 MiPlay 音频会话在进行中"
        pendingSendDevice = null
        stateHolder.clearError()
        NativeCore.miplayStopDiscovery()
        val lan = findLanIpv4() ?: return "未找到可用的局域网 IPv4 网络"
        val config =
            MiPlayReceiverConfig(
                name = DeviceUtils.getLocalDeviceName(context),
                localIp = lan.address,
                interfaceName = lan.interfaceName,
                outputDevice = null,
            )
        val failure = NativeCore.miplayReceiveStart(config)
        if (failure != null) {
            Logger.w(TAG, "MiPlay 接收端启动失败: code=${failure.code} message=${failure.message}")
            reportFailure(failure)
            return failure.message
        }
        activeRole = Role.RECEIVE
        setMiPlayReceiverEnabled(true)
        acquireReceiverResources()
        registerStopReceiver()
        try {
            MiPlayAudioForegroundService.start(context, "局域网设备", "recv")
        } catch (error: Exception) {
            Logger.w(TAG, "启动 MiPlay 接收前台服务失败: ${error.message}", error)
        }
        refreshState()
        return null
    }

    override fun stopReceive() {
        setMiPlayReceiverEnabled(false)
        if (activeRole != Role.RECEIVE) {
            refreshState()
            return
        }
        activeRole = null
        NativeCore.miplayReceiveStop()
        releaseReceiverResources()
        unregisterStopReceiver()
        MiPlayAudioForegroundService.stop(context)
        refreshState()
    }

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
        if (percent !in 0..100) return "音量超出范围"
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

    override fun cleanupMediaProjection() {
        val projection = NativeCore.mediaProjection
        NativeCore.mediaProjection = null
        if (projection != null) runCatching { projection.stop() }
        MediaProjectionForegroundService.stop(context)
    }

    private fun reportFailure(failure: MiPlayFailure): String {
        stateHolder.updateError(failure.code, failure.message)
        return failure.message
    }

    private fun handleTerminalState(state: MiPlayState) {
        val role = activeRole ?: return
        when (role) {
            Role.SEND ->
                if (state.phase == MiPlayPhase.IDLE || state.phase == MiPlayPhase.ERROR || state.phase == MiPlayPhase.STOPPING) {
                    activeRole = null
                    capture?.stop()
                    capture = null
                    clearSendResources()
                }
            Role.RECEIVE ->
                if (state.phase == MiPlayPhase.IDLE || state.phase == MiPlayPhase.ERROR || state.phase == MiPlayPhase.STOPPING) {
                    activeRole = null
                    setMiPlayReceiverEnabled(false)
                    releaseReceiverResources()
                    unregisterStopReceiver()
                    MiPlayAudioForegroundService.stop(context)
                }
        }
    }

    private fun registerStopReceiver() {
        if (stopReceiver != null) return
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    ctx: Context?,
                    intent: Intent?,
                ) {
                    if (intent?.action == MiPlayAudioForegroundService.STOP_ACTION) {
                        when (activeRole) {
                            Role.SEND -> stopSend()
                            Role.RECEIVE -> stopReceive()
                            null -> {
                                stopSend()
                                stopReceive()
                            }
                        }
                    }
                }
            }
        stopReceiver = receiver
        try {
            context.registerReceiver(receiver, IntentFilter(MiPlayAudioForegroundService.STOP_ACTION), Context.RECEIVER_NOT_EXPORTED)
        } catch (error: Exception) {
            stopReceiver = null
            Logger.w(TAG, "注册 MiPlay 停止广播失败: ${error.message}")
        }
    }

    private fun unregisterStopReceiver() {
        val receiver = stopReceiver ?: return
        stopReceiver = null
        runCatching { context.unregisterReceiver(receiver) }
    }

    private fun acquireReceiverResources() {
        val wifi = context.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        if (wifi != null) {
            try {
                val lock =
                    wifi.createMulticastLock("notifyrelay-miplay-receiver").apply {
                        setReferenceCounted(false)
                        acquire()
                    }
                multicastLock = lock
            } catch (error: Exception) {
                Logger.w(TAG, "获取 Wi-Fi 组播锁失败: ${error.message}")
            }
        }
        val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val request =
            AudioFocusRequest
                .Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                ).setOnAudioFocusChangeListener { change ->
                    scope.launch {
                        when (change) {
                            AudioManager.AUDIOFOCUS_LOSS,
                            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
                            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
                            -> {
                                NativeCore.miplayReceiveSuspendOutput()
                                refreshState()
                            }
                            AudioManager.AUDIOFOCUS_GAIN -> {
                                NativeCore.miplayReceiveResumeOutput()
                                refreshState()
                            }
                        }
                    }
                }.build()
        audioFocusRequest = request
        val result = manager.requestAudioFocus(request)
        if (result != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            Logger.w(TAG, "请求音频焦点未获批准")
        }
    }

    private fun releaseReceiverResources() {
        val lock = multicastLock
        multicastLock = null
        runCatching { lock?.release() }
        val request = audioFocusRequest
        audioFocusRequest = null
        if (request != null) {
            val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            runCatching { manager?.abandonAudioFocusRequest(request) }
        }
    }

    private companion object {
        const val TAG = "AndroidMiPlay"
        const val SAMPLE_RATE = 48000
        const val CHANNELS = 2
    }
}
