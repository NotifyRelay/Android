package com.xzyht.notifyrelay.core

import com.xzyht.notifyrelay.domain.feature.media.MiPlayControlAction
import com.xzyht.notifyrelay.domain.feature.media.MiPlayDeviceInfo
import com.xzyht.notifyrelay.domain.feature.media.MiPlayDeviceKind
import com.xzyht.notifyrelay.domain.feature.media.MiPlayFormatInfo
import com.xzyht.notifyrelay.domain.feature.media.MiPlayProtocol
import com.xzyht.notifyrelay.domain.feature.media.MiPlayReceiverInfo
import com.xzyht.notifyrelay.domain.feature.media.MiPlayReceiverStage
import com.xzyht.notifyrelay.domain.feature.media.MiPlayState
import com.xzyht.notifyrelay.core.ffi.MiPlayActionKind as FfiMiPlayActionKind
import com.xzyht.notifyrelay.core.ffi.MiPlayDevice as FfiMiPlayDevice
import com.xzyht.notifyrelay.core.ffi.MiPlayDeviceKind as FfiMiPlayDeviceKind
import com.xzyht.notifyrelay.core.ffi.MiPlayPhase as FfiMiPlayPhase
import com.xzyht.notifyrelay.core.ffi.MiPlayProtocol as FfiMiPlayProtocol
import com.xzyht.notifyrelay.core.ffi.MiPlayReceiverStage as FfiMiPlayReceiverStage
import com.xzyht.notifyrelay.core.ffi.MiPlaySnapshot as FfiMiPlaySnapshot
import com.xzyht.notifyrelay.domain.feature.media.MiPlayPhase as DomainMiPlayPhase

/** 将 FFI 快照映射为领域状态。 */
fun FfiMiPlaySnapshot.toDomainState(): MiPlayState =
    MiPlayState(
        phase =
            when (phase) {
                FfiMiPlayPhase.IDLE -> DomainMiPlayPhase.IDLE
                FfiMiPlayPhase.DISCOVERING -> DomainMiPlayPhase.DISCOVERING
                FfiMiPlayPhase.CONNECTING -> DomainMiPlayPhase.CONNECTING
                FfiMiPlayPhase.STREAMING -> DomainMiPlayPhase.STREAMING
                FfiMiPlayPhase.RECEIVING -> DomainMiPlayPhase.RECEIVING
                FfiMiPlayPhase.STOPPING -> DomainMiPlayPhase.STOPPING
                FfiMiPlayPhase.ERROR -> DomainMiPlayPhase.ERROR
            },
        devices =
            devices.map {
                MiPlayDeviceInfo(
                    id = it.id,
                    name = it.name,
                    kind = it.kind.toDomainKind(),
                    ip = it.ip,
                    controlPort = it.controlPort.toInt(),
                    protocol = it.protocol.toDomainProtocol(),
                )
            },
        selectedDeviceId = selectedDeviceId,
        format =
            format?.let {
                MiPlayFormatInfo(
                    codec = it.codec,
                    sampleRate = it.sampleRate.toInt(),
                    channels = it.channels.toInt(),
                    bitsPerSample = it.bitsPerSample.toInt(),
                )
            },
        receiver =
            receiver?.let {
                MiPlayReceiverInfo(
                    stage = it.stage.toDomainStage(),
                    protocol = it.protocol.toDomainProtocol(),
                    connected = it.connected,
                    playable = it.playable,
                    playing = it.playing,
                    sessionActive = it.sessionActive,
                    outputSuspended = it.outputSuspended,
                    sourceName = it.sourceName,
                    remote = it.remote,
                    trackId = it.trackId,
                    title = it.title,
                    artist = it.artist,
                    album = it.album,
                    artwork = it.artwork,
                    durationMs = it.durationMs,
                    positionMs = it.positionMs,
                    volume = it.volume.toInt(),
                )
            },
        lastErrorCode = lastError?.code,
        lastErrorMessage = lastError?.message,
        droppedAudioChunks = droppedAudioChunks.toLong(),
    )

/** 领域控制动作映射为 FFI 动作。 */
fun MiPlayControlAction.toFfi(): FfiMiPlayActionKind =
    when (this) {
        MiPlayControlAction.TOGGLE -> FfiMiPlayActionKind.TOGGLE
        MiPlayControlAction.PAUSE -> FfiMiPlayActionKind.PAUSE
        MiPlayControlAction.RESUME -> FfiMiPlayActionKind.RESUME
        MiPlayControlAction.PREVIOUS -> FfiMiPlayActionKind.PREVIOUS
        MiPlayControlAction.NEXT -> FfiMiPlayActionKind.NEXT
        MiPlayControlAction.SEEK -> FfiMiPlayActionKind.SEEK
    }

private fun FfiMiPlayDeviceKind.toDomainKind(): MiPlayDeviceKind =
    when (this) {
        FfiMiPlayDeviceKind.SPEAKER -> MiPlayDeviceKind.SPEAKER
        FfiMiPlayDeviceKind.TELEVISION -> MiPlayDeviceKind.TELEVISION
        FfiMiPlayDeviceKind.DISPLAY_SPEAKER -> MiPlayDeviceKind.DISPLAY_SPEAKER
        FfiMiPlayDeviceKind.TABLET -> MiPlayDeviceKind.TABLET
        FfiMiPlayDeviceKind.VEHICLE -> MiPlayDeviceKind.VEHICLE
        FfiMiPlayDeviceKind.RENDERER -> MiPlayDeviceKind.RENDERER
        FfiMiPlayDeviceKind.UNKNOWN -> MiPlayDeviceKind.UNKNOWN
    }

private fun FfiMiPlayProtocol.toDomainProtocol(): MiPlayProtocol =
    when (this) {
        FfiMiPlayProtocol.MI_PLAY -> MiPlayProtocol.MIPLAY
        FfiMiPlayProtocol.MI_CONNECT -> MiPlayProtocol.MI_CONNECT
        FfiMiPlayProtocol.AIR_PLAY -> MiPlayProtocol.AIRPLAY
        FfiMiPlayProtocol.DLNA -> MiPlayProtocol.DLNA
        FfiMiPlayProtocol.UNKNOWN -> MiPlayProtocol.UNKNOWN
    }

private fun FfiMiPlayReceiverStage.toDomainStage(): MiPlayReceiverStage =
    when (this) {
        FfiMiPlayReceiverStage.UNKNOWN -> MiPlayReceiverStage.UNKNOWN
        FfiMiPlayReceiverStage.STARTING -> MiPlayReceiverStage.STARTING
        FfiMiPlayReceiverStage.RECEIVER_READY -> MiPlayReceiverStage.RECEIVER_READY
        FfiMiPlayReceiverStage.TRANSPORT_CONNECTED -> MiPlayReceiverStage.TRANSPORT_CONNECTED
        FfiMiPlayReceiverStage.SECURE_CHANNEL_ESTABLISHED -> MiPlayReceiverStage.SECURE_CHANNEL_ESTABLISHED
        FfiMiPlayReceiverStage.IDENTITY_EXCHANGED -> MiPlayReceiverStage.IDENTITY_EXCHANGED
        FfiMiPlayReceiverStage.CAPABILITIES_EXCHANGED -> MiPlayReceiverStage.CAPABILITIES_EXCHANGED
        FfiMiPlayReceiverStage.MEDIA_SESSION_ESTABLISHED -> MiPlayReceiverStage.MEDIA_SESSION_ESTABLISHED
        FfiMiPlayReceiverStage.TRANSPORT_DISCONNECTED -> MiPlayReceiverStage.TRANSPORT_DISCONNECTED
    }

/** 将保存的领域设备映射为 FFI 设备记录。 */
fun MiPlayDeviceInfo.toFfi(): FfiMiPlayDevice =
    FfiMiPlayDevice(
        id = id,
        name = name,
        kind = kind.toFfiKind(),
        ip = ip,
        controlPort = controlPort.toUShort(),
        protocol = protocol.toFfiProtocol(),
    )

private fun MiPlayDeviceKind.toFfiKind(): FfiMiPlayDeviceKind =
    when (this) {
        MiPlayDeviceKind.SPEAKER -> FfiMiPlayDeviceKind.SPEAKER
        MiPlayDeviceKind.TELEVISION -> FfiMiPlayDeviceKind.TELEVISION
        MiPlayDeviceKind.DISPLAY_SPEAKER -> FfiMiPlayDeviceKind.DISPLAY_SPEAKER
        MiPlayDeviceKind.TABLET -> FfiMiPlayDeviceKind.TABLET
        MiPlayDeviceKind.VEHICLE -> FfiMiPlayDeviceKind.VEHICLE
        MiPlayDeviceKind.RENDERER -> FfiMiPlayDeviceKind.RENDERER
        MiPlayDeviceKind.UNKNOWN -> FfiMiPlayDeviceKind.UNKNOWN
    }

private fun MiPlayProtocol.toFfiProtocol(): FfiMiPlayProtocol =
    when (this) {
        MiPlayProtocol.MIPLAY -> FfiMiPlayProtocol.MI_PLAY
        MiPlayProtocol.MI_CONNECT -> FfiMiPlayProtocol.MI_CONNECT
        MiPlayProtocol.AIRPLAY -> FfiMiPlayProtocol.AIR_PLAY
        MiPlayProtocol.DLNA -> FfiMiPlayProtocol.DLNA
        MiPlayProtocol.UNKNOWN -> FfiMiPlayProtocol.UNKNOWN
    }
