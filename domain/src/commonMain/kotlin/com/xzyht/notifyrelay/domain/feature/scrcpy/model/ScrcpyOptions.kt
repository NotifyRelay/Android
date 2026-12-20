package com.xzyht.notifyrelay.domain.feature.scrcpy.model

/** scrcpy 的固定选项表与命令行生成。 */
object ScrcpyOptions {
    /** 显示方向；下标即 [ScrcpySettings.displayOrientation] 的取值。 */
    val displayOrientations: List<String> =
        listOf("", "0", "90", "180", "270", "flip0", "flip90", "flip180", "flip270")

    /** 视频编解码器候选标识，空串表示由 scrcpy 决定。 */
    val videoCodecs: List<String> = listOf("", "h264", "h265", "av1")

    /** 音频编解码器候选标识，空串表示由 scrcpy 决定。 */
    val audioCodecs: List<String> = listOf("", "opus", "aac", "flac", "raw")

    /** 视频编解码器显示名；未知标识回落为标识本身。 */
    val videoCodecLabels: Map<String, String> =
        mapOf("" to "默认", "h264" to "H.264", "h265" to "H.265", "av1" to "AV1")

    /** 音频编解码器显示名；未知标识回落为标识本身。 */
    val audioCodecLabels: Map<String, String> =
        mapOf("" to "默认", "opus" to "Opus", "aac" to "AAC", "flac" to "FLAC", "raw" to "RAW")

    /**
     * 生成 scrcpy 参数列表。
     *
     * 参数顺序固定：设备序列号 → 启动应用 → 自定义参数 → 通用开关 → 视频 → 音频 → 虚拟显示。
     * 返回值为参数列表，不含可执行文件本身。
     *
     * @param settings 设备配置
     * @param serial 目标设备序列号（`adb devices` 中的标识）
     * @param startApp 启动后要拉起的包名；为空表示仅投屏
     * @param windowTitle 窗口标题；仅在 [startApp] 非空时生效
     */
    fun buildArguments(
        settings: ScrcpySettings,
        serial: String,
        startApp: String = "",
        windowTitle: String = "",
    ): List<String> {
        val args = mutableListOf("-s", serial)

        if (startApp.isNotBlank()) {
            args.add("--start-app=" + startApp)
            if (windowTitle.isNotBlank()) args.add("--window-title=" + windowTitle)
        }

        if (settings.customArguments.isNotBlank()) {
            args.addAll(
                settings.customArguments
                    .trim()
                    .split(WHITESPACE)
                    .filter { it.isNotBlank() },
            )
        }

        // 通用
        if (settings.noVideo) args.add("--no-video")
        if (settings.noControl) args.add("--no-control")
        if (settings.screenOff) args.add("--turn-screen-off")
        if (settings.physicalKeyboard) args.add("--keyboard=uhid")

        // 视频
        if (!settings.noVideo) {
            if (settings.videoCodec.isNotBlank()) args.add("--video-codec=" + settings.videoCodec)
            if (settings.videoEncoder.isNotBlank()) args.add("--video-encoder=" + settings.videoEncoder)
            if (settings.videoCodecOptions.isNotBlank()) args.add("--video-codec-options=" + settings.videoCodecOptions)
            if (settings.cameraId.isNotBlank()) args.add("--camera-id=" + settings.cameraId)
            cameraSizeValue(settings).takeIf { it.isNotBlank() }?.let { args.add("--camera-size=" + it) }
            if (settings.cameraAspectRatio.isNotBlank()) args.add("--camera-ar=" + settings.cameraAspectRatio)
            if (settings.cameraFps.isNotBlank()) args.add("--camera-fps=" + settings.cameraFps)
            if (settings.cameraHighSpeed) args.add("--camera-high-speed")
            if (settings.maxSize.isNotBlank()) args.add("--max-size=" + settings.maxSize)
            formatBitrate(settings.videoBitrate, "M")?.let { args.add("--video-bit-rate=" + it) }
            if (settings.videoBuffer.isNotBlank()) args.add("--video-buffer=" + settings.videoBuffer)
            if (settings.maxFps.isNotBlank()) args.add("--max-fps=" + settings.maxFps)
            buildCrop(settings)?.let { args.add("--crop=" + it) }
            displayOrientations.getOrNull(settings.displayOrientation)?.takeIf { it.isNotBlank() }?.let {
                args.add("--orientation=" + it)
            }
            if (settings.displayId.isNotBlank()) args.add("--display-id=" + settings.displayId)
        }

        // 音频
        if (!settings.audioEnabled) {
            args.add("--no-audio")
        } else {
            if (settings.audioCodec.isNotBlank()) args.add("--audio-codec=" + settings.audioCodec)
            if (settings.audioEncoder.isNotBlank()) args.add("--audio-encoder=" + settings.audioEncoder)
            if (settings.audioCodecOptions.isNotBlank()) args.add("--audio-codec-options=" + settings.audioCodecOptions)
            formatBitrate(settings.audioBitrate, "K")?.let { args.add("--audio-bit-rate=" + it) }
            if (settings.audioBuffer.isNotBlank()) args.add("--audio-buffer=" + settings.audioBuffer)
            if (settings.audioOutputBuffer.isNotBlank()) args.add("--audio-output-buffer=" + settings.audioOutputBuffer)
            audioSourceValue(settings).takeIf { it.isNotBlank() }?.let { args.add("--audio-source=" + it) }
            if (settings.forwardMicrophone && audioSourceValue(settings) != "mic") args.add("--audio-source=mic")
            if (settings.audioDup) args.add("--audio-dup")
            if (settings.audioPlaybackDisabled) args.add("--no-audio-playback")
            if (settings.requireAudio) args.add("--require-audio")
        }

        // 虚拟显示：仅在带 --start-app 启动应用时生效
        if (startApp.isNotBlank() && settings.virtualDisplayEnabled) {
            val newDisplay = buildNewDisplay(settings)
            args.add(if (newDisplay.isEmpty()) "--new-display" else "--new-display=" + newDisplay)
        }

        return args
    }

    /** 摄像头分辨率取值：[ScrcpySettings.cameraSize] 为 `custom` 时取自定义值。 */
    fun cameraSizeValue(settings: ScrcpySettings): String = if (settings.cameraSize == CAMERA_SIZE_CUSTOM) settings.cameraSizeCustom else settings.cameraSize

    /** 音频来源取值：[ScrcpySettings.audioSource] 为 `custom` 时取自定义值。 */
    fun audioSourceValue(settings: ScrcpySettings): String = if (settings.audioSource == AUDIO_SOURCE_CUSTOM) settings.audioSourceCustom else settings.audioSource

    /**
     * 裁剪参数 `width:height:x:y`。
     *
     * 宽度与高度必须为正整数，偏移须为非负整数；任一不合法时返回 null（跳过该参数）。
     */
    fun buildCrop(settings: ScrcpySettings): String? {
        val w = settings.cropWidth.toIntOrNull()?.takeIf { it > 0 } ?: return null
        val h = settings.cropHeight.toIntOrNull()?.takeIf { it > 0 } ?: return null
        val ox = settings.cropX.toIntOrNull()?.takeIf { it >= 0 } ?: return null
        val oy = settings.cropY.toIntOrNull()?.takeIf { it >= 0 } ?: return null
        return "$w:$h:$ox:$oy"
    }

    /**
     * 虚拟显示参数 `widthxheight/dpi`。
     *
     * 只给出可用的部分：宽高同时有效才写尺寸段，dpi 单独有效时只写 `/dpi`；
     * 全空返回空串，由调用方写裸 `--new-display`。
     */
    fun buildNewDisplay(settings: ScrcpySettings): String {
        val w = settings.newDisplayWidth.toIntOrNull()?.takeIf { it > 0 }
        val h = settings.newDisplayHeight.toIntOrNull()?.takeIf { it > 0 }
        val d = settings.newDisplayDpi.toIntOrNull()?.takeIf { it > 0 }
        val size = if (w != null && h != null) w.toString() + "x" + h else ""
        return when {
            size.isNotEmpty() && d != null -> size + "/" + d
            size.isNotEmpty() -> size
            d != null -> "/" + d
            else -> ""
        }
    }

    /**
     * 码率格式化。
     *
     * 配置存数值，scrcpy 命令行要求带单位：纯数字按 [unit] 补后缀，已带 M/K/G 则原样返回。
     *
     * @return 可用的码率文本；无法解析时返回 null（跳过该参数）
     */
    private fun formatBitrate(
        raw: String,
        unit: String,
    ): String? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        val last = text.last().uppercaseChar()
        if (last == 'M' || last == 'K' || last == 'G') return text
        val number = text.toDoubleOrNull() ?: return null
        val normalized = if (number == number.toLong().toDouble()) number.toLong().toString() else number.toString()
        return normalized + unit
    }

    /** [ScrcpySettings.cameraSize] 表示「自定义」的取值。 */
    const val CAMERA_SIZE_CUSTOM = "custom"

    /** [ScrcpySettings.audioSource] 表示「自定义」的取值。 */
    const val AUDIO_SOURCE_CUSTOM = "custom"

    private val WHITESPACE = Regex("\\s+")
}
