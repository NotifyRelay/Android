package com.xzyht.notifyrelay.data.config

import com.xzyht.notifyrelay.data.AppPreferences
import com.xzyht.notifyrelay.data.PrefNamespace
import com.xzyht.notifyrelay.data.prefBoolean
import com.xzyht.notifyrelay.data.prefInt
import com.xzyht.notifyrelay.data.prefString
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpyPreferenceKeys
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpySettings

/**
 * 旧版逐键配置的读取与迁移。
 *
 * 旧版把每个字段单独写成 `scrcpy_<字段>` 键；当前版本把整份配置写成 JSON 文档，
 * 见 [ScrcpySettingsStore]。本对象只在全局文档缺失时回读旧键一次，
 * 供 [ScrcpySettingsStore.migrateLegacyIfNeeded] 构造首份文档。
 */
internal object ScrcpyLegacySettings {
    /** 旧键是否仍存在于存储中。 */
    fun isPresent(): Boolean =
        AppPreferences.get(prefString(ScrcpyPreferenceKeys.VIDEO_CODEC, PrefNamespace.SCRCPY), "").isNotBlank() ||
            AppPreferences.get(prefString(ScrcpyPreferenceKeys.VIDEO_BIT_RATE_INPUT, PrefNamespace.SCRCPY), "").isNotBlank()

    /** 按旧键读取一份配置。 */
    fun load(): ScrcpySettings {
        val d = ScrcpySettings()
        return ScrcpySettings(
            videoCodec = string(ScrcpyPreferenceKeys.VIDEO_CODEC, d.videoCodec),
            videoEncoder = string(ScrcpyPreferenceKeys.VIDEO_ENCODER, d.videoEncoder),
            videoCodecOptions =
                string(
                    ScrcpyPreferenceKeys.VIDEO_CODEC_OPTION,
                    d.videoCodecOptions,
                ),
            videoBitrate = string(ScrcpyPreferenceKeys.VIDEO_BIT_RATE_INPUT, d.videoBitrate),
            maxSize = string(ScrcpyPreferenceKeys.MAX_SIZE_INPUT, d.maxSize),
            maxFps = string(ScrcpyPreferenceKeys.MAX_FPS_INPUT, d.maxFps),
            videoBuffer = string(ScrcpyPreferenceKeys.VIDEO_BUFFER, d.videoBuffer),
            displayOrientation = displayOrientation(d.displayOrientation),
            videoSource = string(ScrcpyPreferenceKeys.VIDEO_SOURCE_PRESET, d.videoSource),
            displayId = string(ScrcpyPreferenceKeys.DISPLAY_ID, d.displayId),
            cameraId = string(ScrcpyPreferenceKeys.CAMERA_ID, d.cameraId),
            cameraFacing = string(ScrcpyPreferenceKeys.CAMERA_FACING_PRESET, d.cameraFacing),
            cameraSize = string(ScrcpyPreferenceKeys.CAMERA_SIZE_PRESET, d.cameraSize),
            cameraSizeCustom = string(ScrcpyPreferenceKeys.CAMERA_SIZE_CUSTOM, d.cameraSizeCustom),
            cameraAspectRatio = string(ScrcpyPreferenceKeys.CAMERA_AR, d.cameraAspectRatio),
            cameraFps = string(ScrcpyPreferenceKeys.CAMERA_FPS, d.cameraFps),
            cameraHighSpeed = bool(ScrcpyPreferenceKeys.CAMERA_HIGH_SPEED, d.cameraHighSpeed),
            audioEnabled = bool(ScrcpyPreferenceKeys.AUDIO_ENABLED, d.audioEnabled),
            audioCodec = string(ScrcpyPreferenceKeys.AUDIO_CODEC, d.audioCodec),
            audioEncoder = string(ScrcpyPreferenceKeys.AUDIO_ENCODER, d.audioEncoder),
            audioCodecOptions =
                string(
                    ScrcpyPreferenceKeys.AUDIO_CODEC_OPTION,
                    d.audioCodecOptions,
                ),
            audioBitrate = string(ScrcpyPreferenceKeys.AUDIO_BIT_RATE_INPUT, d.audioBitrate),
            audioBuffer = string(ScrcpyPreferenceKeys.AUDIO_BUFFER, d.audioBuffer),
            audioOutputBuffer =
                string(
                    ScrcpyPreferenceKeys.AUDIO_OUTPUT_BUFFER,
                    d.audioOutputBuffer,
                ),
            audioSource = string(ScrcpyPreferenceKeys.AUDIO_SOURCE_PRESET, d.audioSource),
            audioSourceCustom =
                string(
                    ScrcpyPreferenceKeys.AUDIO_SOURCE_CUSTOM,
                    d.audioSourceCustom,
                ),
            audioDup = bool(ScrcpyPreferenceKeys.AUDIO_DUP, d.audioDup),
            audioPlaybackDisabled =
                bool(
                    ScrcpyPreferenceKeys.NO_AUDIO_PLAYBACK,
                    d.audioPlaybackDisabled,
                ),
            requireAudio = bool(ScrcpyPreferenceKeys.REQUIRE_AUDIO, d.requireAudio),
            forwardMicrophone = bool(ScrcpyPreferenceKeys.FORWARD_MICROPHONE, d.forwardMicrophone),
            screenOff = bool(ScrcpyPreferenceKeys.TURN_SCREEN_OFF, d.screenOff),
            noControl = bool(ScrcpyPreferenceKeys.NO_CONTROL, d.noControl),
            noVideo = bool(ScrcpyPreferenceKeys.NO_VIDEO, d.noVideo),
            physicalKeyboard = bool(ScrcpyPreferenceKeys.PHYSICAL_KEYBOARD, d.physicalKeyboard),
            customArguments = string(ScrcpyPreferenceKeys.CUSTOM_ARGUMENTS, d.customArguments),
            cropWidth = string(ScrcpyPreferenceKeys.CROP_WIDTH, d.cropWidth),
            cropHeight = string(ScrcpyPreferenceKeys.CROP_HEIGHT, d.cropHeight),
            cropX = string(ScrcpyPreferenceKeys.CROP_X, d.cropX),
            cropY = string(ScrcpyPreferenceKeys.CROP_Y, d.cropY),
            newDisplayWidth = string(ScrcpyPreferenceKeys.NEW_DISPLAY_WIDTH, d.newDisplayWidth),
            newDisplayHeight = string(ScrcpyPreferenceKeys.NEW_DISPLAY_HEIGHT, d.newDisplayHeight),
            newDisplayDpi = string(ScrcpyPreferenceKeys.NEW_DISPLAY_DPI, d.newDisplayDpi),
            virtualDisplayEnabled =
                bool(
                    ScrcpyPreferenceKeys.VIRTUAL_DISPLAY_ENABLED,
                    d.virtualDisplayEnabled,
                ),
            customServerUri =
                string(
                    ScrcpyPreferenceKeys.CUSTOM_SERVER_URI,
                    "",
                ).takeIf { it.isNotBlank() },
            serverRemotePath = string(ScrcpyPreferenceKeys.SERVER_REMOTE_PATH, d.serverRemotePath),
            lowLatency = bool(ScrcpyPreferenceKeys.LOW_LATENCY, d.lowLatency),
            adbPairingAutoDiscoverOnDialogOpen =
                bool(
                    ScrcpyPreferenceKeys.ADB_PAIRING_AUTO_DISCOVER_ON_DIALOG_OPEN,
                    d.adbPairingAutoDiscoverOnDialogOpen,
                ),
            adbAutoReconnectPairedDevice =
                bool(
                    ScrcpyPreferenceKeys.ADB_AUTO_RECONNECT_PAIRED_DEVICE,
                    d.adbAutoReconnectPairedDevice,
                ),
            adbMdnsLanDiscoveryEnabled =
                bool(
                    ScrcpyPreferenceKeys.ADB_MDNS_LAN_DISCOVERY,
                    d.adbMdnsLanDiscoveryEnabled,
                ),
            fullscreenDebugInfoEnabled =
                bool(
                    ScrcpyPreferenceKeys.FULLSCREEN_DEBUG_INFO,
                    d.fullscreenDebugInfoEnabled,
                ),
            showFullscreenVirtualButtons =
                bool(
                    ScrcpyPreferenceKeys.SHOW_FULLSCREEN_VIRTUAL_BUTTONS,
                    d.showFullscreenVirtualButtons,
                ),
            keepScreenOnWhenStreamingEnabled =
                bool(
                    ScrcpyPreferenceKeys.KEEP_SCREEN_ON_WHEN_STREAMING,
                    d.keepScreenOnWhenStreamingEnabled,
                ),
            virtualButtonsLayout =
                string(
                    ScrcpyPreferenceKeys.VIRTUAL_BUTTONS_LAYOUT,
                    d.virtualButtonsLayout,
                ),
        )
    }

    private fun string(
        key: String,
        default: String,
    ): String = AppPreferences.get(prefString(key, PrefNamespace.SCRCPY), default)

    private fun bool(
        key: String,
        default: Boolean,
    ): Boolean = AppPreferences.get(prefBoolean(key, PrefNamespace.SCRCPY), default)

    private fun displayOrientation(default: Int): Int = AppPreferences.get(prefInt(ScrcpyPreferenceKeys.DISPLAY_ORIENTATION, PrefNamespace.SCRCPY), default)
}
