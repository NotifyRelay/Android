package com.xzyht.notifyrelay.core

import com.xzyht.notifyrelay.domain.feature.media.MiPlayControlAction
import com.xzyht.notifyrelay.domain.feature.media.MiPlayDeviceInfo
import com.xzyht.notifyrelay.domain.feature.media.MiPlayFormatInfo
import com.xzyht.notifyrelay.domain.feature.media.MiPlayReceiverInfo
import com.xzyht.notifyrelay.domain.feature.media.MiPlayState
import com.xzyht.notifyrelay.core.ffi.MiPlayActionKind as FfiMiPlayActionKind
import com.xzyht.notifyrelay.core.ffi.MiPlaySnapshot as FfiMiPlaySnapshot

/** 将 FFI 快照映射为领域状态。 */
fun FfiMiPlaySnapshot.toDomainState(): MiPlayState =
    MiPlayState(
        phase = phase.name,
        devices =
            devices.map {
                MiPlayDeviceInfo(
                    id = it.id,
                    name = it.name,
                    kind = it.kind,
                    ip = it.ip,
                    controlPort = it.controlPort.toInt(),
                    protocol = it.protocol,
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
                    stage = it.stage,
                    protocol = it.protocol,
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
