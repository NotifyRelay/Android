package com.xzyht.notifyrelay.shared.ui.pages.scrcpy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpyOptions
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpyPresets
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.LocalScrcpySessionPort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalToastPort
import com.xzyht.notifyrelay.shared.ui.common.glass.appDigitInputTransformation
import com.xzyht.notifyrelay.shared.ui.common.glass.rememberAppTextFieldState
import com.xzyht.notifyrelay.shared.ui.common.layout.AppPageLazyColumn
import com.xzyht.notifyrelay.shared.ui.common.layout.SuperSlide
import com.xzyht.notifyrelay.shared.ui.common.preference.MiuixSpinnerOption
import com.xzyht.notifyrelay.shared.ui.common.preference.MiuixSpinnerPreference
import com.xzyht.notifyrelay.shared.ui.common.theme.UiSpacing
import com.xzyht.notifyrelay.shared.ui.navigation.LocalNavigator
import com.xzyht.notifyrelay.shared.ui.pages.settings.ScrcpySessionHolder
import com.xzyht.notifyrelay.shared.ui.pages.settings.ScrcpySettingsHost
import com.xzyht.notifyrelay.shared.ui.pages.settings.rememberScrcpyDeviceSettings
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import kotlin.math.roundToInt

private val AUDIO_SOURCE_OPTIONS =
    listOf(
        "output" to "output",
        "playback" to "playback",
        "mic" to "mic",
        "mic-unprocessed" to "mic-unprocessed",
        "mic-camcorder" to "mic-camcorder",
        "mic-voice-recognition" to "mic-voice-recognition",
        "mic-voice-communication" to "mic-voice-communication",
        "voice-call" to "voice-call",
        "voice-call-uplink" to "voice-call-uplink",
        "voice-call-downlink" to "voice-call-downlink",
        "voice-performance" to "voice-performance",
        "custom" to "自定义",
    )

private val VIDEO_SOURCE_OPTIONS = listOf("display" to "display", "camera" to "camera")

private val CAMERA_FACING_OPTIONS =
    listOf(
        "" to "默认",
        "front" to "front",
        "back" to "back",
        "external" to "external",
    )

/**
 * 投屏高级参数页。
 *
 * 会话进行中禁止修改参数：需要改动时先停止投屏。编码器与摄像头尺寸列表来自设备实测，
 * 经会话端口按需刷新。
 */
@Composable
fun ScrcpyAdvancedPage() {
    val navigator = LocalNavigator.current
    val sessionPort = LocalScrcpySessionPort.current
    val toast = LocalToastPort.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    ScrcpySettingsHost(title = "高级参数", onBack = { navigator.pop() }) { settingsPort ->
        val deviceSettings = rememberScrcpyDeviceSettings(settingsPort)
        val deviceUuid = deviceSettings.deviceUuid
        val settings = deviceSettings.settings
        val sessionStarted = ScrcpySessionHolder.running

        // 已读取的编码器与摄像头尺寸列表跨旋转保留：刷新是显式动作，重建不清空
        var videoEncoderOptions by rememberSaveable { mutableStateOf(emptyList<String>()) }
        var audioEncoderOptions by rememberSaveable { mutableStateOf(emptyList<String>()) }
        var cameraSizeOptions by rememberSaveable { mutableStateOf(emptyList<String>()) }
        var videoEncoderTypeMap by rememberSaveable { mutableStateOf(emptyMap<String, String>()) }
        var audioEncoderTypeMap by rememberSaveable { mutableStateOf(emptyMap<String, String>()) }

        val update = deviceSettings.update

        val cameraIdState = rememberAppTextFieldState(settings.cameraId) { update(settings.copy(cameraId = it)) }
        val cameraSizeCustomState = rememberAppTextFieldState(settings.cameraSizeCustom) { update(settings.copy(cameraSizeCustom = it)) }
        val cameraAspectRatioState = rememberAppTextFieldState(settings.cameraAspectRatio) { update(settings.copy(cameraAspectRatio = it)) }
        val audioSourceCustomState = rememberAppTextFieldState(settings.audioSourceCustom) { update(settings.copy(audioSourceCustom = it)) }
        val videoCodecOptionsState = rememberAppTextFieldState(settings.videoCodecOptions) { update(settings.copy(videoCodecOptions = it)) }
        val audioCodecOptionsState = rememberAppTextFieldState(settings.audioCodecOptions) { update(settings.copy(audioCodecOptions = it)) }
        val customArgumentsState = rememberAppTextFieldState(settings.customArguments) { update(settings.copy(customArguments = it)) }

        val maxSizeIndex = presetIndexOf(settings.maxSize, ScrcpyPresets.MaxSize)
        val maxFpsIndex = presetIndexOf(settings.maxFps, ScrcpyPresets.MaxFPS)
        val cameraFpsIndex = presetIndexOf(settings.cameraFps, ScrcpyPresets.CameraFPS)

        val audioSourceIndex = AUDIO_SOURCE_OPTIONS.indexOfFirst { it.first == settings.audioSource }.coerceAtLeast(0)
        val videoSourceIndex = VIDEO_SOURCE_OPTIONS.indexOfFirst { it.first == settings.videoSource }.coerceAtLeast(0)
        val cameraFacingIndex = CAMERA_FACING_OPTIONS.indexOfFirst { it.first == settings.cameraFacing }.coerceAtLeast(0)

        val videoEncoderItems = listOf("默认") + videoEncoderOptions
        val audioEncoderItems = listOf("默认") + audioEncoderOptions
        val videoEncoderIndex = (videoEncoderOptions.indexOf(settings.videoEncoder) + 1).coerceAtLeast(0)
        val audioEncoderIndex = (audioEncoderOptions.indexOf(settings.audioEncoder) + 1).coerceAtLeast(0)
        val cameraSizeItems = listOf("默认") + cameraSizeOptions + listOf("自定义")
        val cameraSizeIndex =
            when (settings.cameraSize) {
                ScrcpyOptions.CAMERA_SIZE_CUSTOM -> cameraSizeOptions.size + 1
                in cameraSizeOptions -> cameraSizeOptions.indexOf(settings.cameraSize) + 1
                else -> 0
            }

        fun refreshEncoders() {
            val port = sessionPort ?: return
            scope.launch {
                runCatching { port.listEncoders() }
                    .onSuccess { lists ->
                        videoEncoderOptions = lists.videoEncoders
                        audioEncoderOptions = lists.audioEncoders
                        videoEncoderTypeMap = lists.videoEncoderTypes
                        audioEncoderTypeMap = lists.audioEncoderTypes
                        if (settings.videoEncoder.isNotBlank() && settings.videoEncoder !in lists.videoEncoders) {
                            update(settings.copy(videoEncoder = ""))
                        }
                        if (settings.audioEncoder.isNotBlank() && settings.audioEncoder !in lists.audioEncoders) {
                            update(settings.copy(audioEncoder = ""))
                        }
                        toast.short("编码器列表已刷新")
                    }.onFailure { error -> toast.short("读取编码器列表失败：" + (error.message ?: error.javaClass.simpleName)) }
            }
        }

        fun refreshCameraSizes() {
            val port = sessionPort ?: return
            scope.launch {
                runCatching { port.listCameraSizes() }
                    .onSuccess { sizes ->
                        cameraSizeOptions = sizes
                        if (settings.cameraSize.isNotBlank() &&
                            settings.cameraSize != ScrcpyOptions.CAMERA_SIZE_CUSTOM &&
                            settings.cameraSize !in sizes
                        ) {
                            update(settings.copy(cameraSize = ""))
                        }
                        toast.short("摄像头尺寸已刷新：" + sizes.size + " 项")
                    }.onFailure { error -> toast.short("读取摄像头尺寸失败：" + (error.message ?: error.javaClass.simpleName)) }
            }
        }

        AppPageLazyColumn(contentPadding = PaddingValues(0.dp), scrollBehavior = null) {
            item {
                Card {
                    SwitchPreference(
                        title = "启动后关闭屏幕",
                        summary = "--turn-screen-off",
                        checked = settings.screenOff,
                        onCheckedChange = { update(settings.copy(screenOff = it)) },
                        enabled = !sessionStarted && !settings.noControl,
                    )
                    SwitchPreference(
                        title = "禁用控制",
                        summary = "--no-control",
                        checked = settings.noControl,
                        onCheckedChange = { update(settings.copy(noControl = it)) },
                        enabled = !sessionStarted,
                    )
                    SwitchPreference(
                        title = "禁用视频",
                        summary = "--no-video",
                        checked = settings.noVideo,
                        onCheckedChange = { update(settings.copy(noVideo = it)) },
                        enabled = !sessionStarted,
                    )
                    SwitchPreference(
                        title = "物理键盘",
                        summary = "--keyboard=uhid",
                        checked = settings.physicalKeyboard,
                        onCheckedChange = { update(settings.copy(physicalKeyboard = it)) },
                        enabled = !sessionStarted,
                    )
                }
            }

            item {
                Card {
                    MiuixSpinnerPreference(
                        title = "视频来源",
                        summary = "--video-source",
                        options = VIDEO_SOURCE_OPTIONS.map { MiuixSpinnerOption(title = it.second) },
                        selectedIndex = videoSourceIndex,
                        onSelectedIndexChange = { update(settings.copy(videoSource = VIDEO_SOURCE_OPTIONS[it].first)) },
                        enabled = !sessionStarted,
                    )
                    if (settings.videoSource == "display") {
                        NumericField(
                            value = settings.displayId,
                            label = "--display-id",
                            focusManager = focusManager,
                            onValueChange = { update(settings.copy(displayId = it)) },
                        )
                    }
                    if (settings.videoSource == "camera") {
                        TextField(
                            state = cameraIdState,
                            label = "--camera-id",
                            lineLimits = TextFieldLineLimits.SingleLine,
                            modifier = fieldModifier(),
                        )
                        ArrowPreference(
                            title = "重新获取摄像头尺寸",
                            summary = "--list-camera-sizes",
                            onClick = { refreshCameraSizes() },
                            enabled = !sessionStarted && sessionPort != null,
                        )
                        MiuixSpinnerPreference(
                            title = "摄像头朝向",
                            summary = "--camera-facing",
                            options = CAMERA_FACING_OPTIONS.map { MiuixSpinnerOption(title = it.second) },
                            selectedIndex = cameraFacingIndex,
                            onSelectedIndexChange = { update(settings.copy(cameraFacing = CAMERA_FACING_OPTIONS[it].first)) },
                            enabled = !sessionStarted,
                        )
                        MiuixSpinnerPreference(
                            title = "摄像头分辨率",
                            summary = "--camera-size",
                            options = cameraSizeItems.map { MiuixSpinnerOption(title = it) },
                            selectedIndex =
                                cameraSizeIndex.coerceIn(0, (cameraSizeItems.size - 1).coerceAtLeast(0)),
                            onSelectedIndexChange = { index ->
                                val next =
                                    when (index) {
                                        0 -> ""
                                        cameraSizeItems.lastIndex -> ScrcpyOptions.CAMERA_SIZE_CUSTOM
                                        else -> cameraSizeItems[index]
                                    }
                                update(settings.copy(cameraSize = next))
                            },
                            enabled = !sessionStarted,
                        )
                        if (settings.cameraSize == ScrcpyOptions.CAMERA_SIZE_CUSTOM) {
                            TextField(
                                state = cameraSizeCustomState,
                                label = "--camera-size",
                                lineLimits = TextFieldLineLimits.SingleLine,
                                modifier = fieldModifier(),
                            )
                        }
                        TextField(
                            state = cameraAspectRatioState,
                            label = "--camera-ar",
                            lineLimits = TextFieldLineLimits.SingleLine,
                            modifier = fieldModifier(),
                        )
                        SuperSlide(
                            title = "摄像头帧率",
                            summary = "--camera-fps",
                            value = cameraFpsIndex.toFloat(),
                            onValueChange = { value ->
                                val index = value.roundToInt().coerceIn(0, ScrcpyPresets.CameraFPS.lastIndex)
                                val preset = ScrcpyPresets.CameraFPS[index]
                                update(settings.copy(cameraFps = if (preset == 0) "" else preset.toString()))
                            },
                            valueRange = 0f..ScrcpyPresets.CameraFPS.lastIndex.toFloat(),
                            steps = (ScrcpyPresets.CameraFPS.size - 2).coerceAtLeast(0),
                            enabled = !sessionStarted,
                            unit = "fps",
                            zeroStateText = "默认",
                            showUnitWhenZeroState = false,
                            showKeyPoints = true,
                            keyPoints = ScrcpyPresets.CameraFPS.indices.map { it.toFloat() },
                            displayText = settings.cameraFps,
                            inputHint = "0 或留空表示默认",
                            inputInitialValue = settings.cameraFps,
                            inputFilter = { it.filter(Char::isDigit) },
                            inputValueRange = 0f..Float.MAX_VALUE,
                            onInputConfirm = { raw ->
                                val normalized = raw.ifBlank { "" }
                                update(settings.copy(cameraFps = if (normalized == "0") "" else normalized))
                            },
                        )
                        SwitchPreference(
                            title = "高帧率模式",
                            summary = "--camera-high-speed",
                            checked = settings.cameraHighSpeed,
                            onCheckedChange = { update(settings.copy(cameraHighSpeed = it)) },
                            enabled = !sessionStarted,
                        )
                    }
                }
            }

            item {
                Card {
                    MiuixSpinnerPreference(
                        title = "音频来源",
                        summary = "--audio-source",
                        options = AUDIO_SOURCE_OPTIONS.map { MiuixSpinnerOption(title = it.second) },
                        selectedIndex = audioSourceIndex,
                        onSelectedIndexChange = { update(settings.copy(audioSource = AUDIO_SOURCE_OPTIONS[it].first)) },
                        enabled = !sessionStarted && settings.audioEnabled,
                    )
                    if (settings.audioSource == ScrcpyOptions.AUDIO_SOURCE_CUSTOM) {
                        TextField(
                            state = audioSourceCustomState,
                            label = "--audio-source",
                            lineLimits = TextFieldLineLimits.SingleLine,
                            modifier = fieldModifier(),
                        )
                    }
                    SwitchPreference(
                        title = "音频双路输出",
                        summary = "--audio-dup",
                        checked = settings.audioDup,
                        onCheckedChange = { update(settings.copy(audioDup = it)) },
                        enabled = !sessionStarted && settings.audioEnabled,
                    )
                    SwitchPreference(
                        title = "仅转发不播放",
                        summary = "--no-audio-playback",
                        checked = settings.audioPlaybackDisabled,
                        onCheckedChange = { update(settings.copy(audioPlaybackDisabled = it)) },
                        enabled = !sessionStarted && settings.audioEnabled,
                    )
                    SwitchPreference(
                        title = "音频失败时终止",
                        summary = "--require-audio",
                        checked = settings.requireAudio,
                        onCheckedChange = { update(settings.copy(requireAudio = it)) },
                        enabled = !sessionStarted && settings.audioEnabled,
                    )
                }
            }

            item {
                Card {
                    SuperSlide(
                        title = "最大分辨率",
                        summary = "--max-size",
                        value = maxSizeIndex.toFloat(),
                        onValueChange = { value ->
                            val index = value.roundToInt().coerceIn(0, ScrcpyPresets.MaxSize.lastIndex)
                            val preset = ScrcpyPresets.MaxSize[index]
                            update(settings.copy(maxSize = if (preset == 0) "" else preset.toString()))
                        },
                        valueRange = 0f..ScrcpyPresets.MaxSize.lastIndex.toFloat(),
                        steps = (ScrcpyPresets.MaxSize.size - 2).coerceAtLeast(0),
                        enabled = !sessionStarted,
                        unit = "px",
                        zeroStateText = "关闭",
                        showUnitWhenZeroState = false,
                        showKeyPoints = true,
                        keyPoints = ScrcpyPresets.MaxSize.indices.map { it.toFloat() },
                        displayText = settings.maxSize,
                        inputHint = "0 或留空表示关闭",
                        inputInitialValue = settings.maxSize,
                        inputFilter = { it.filter(Char::isDigit) },
                        inputValueRange = 0f..Float.MAX_VALUE,
                        onInputConfirm = { raw ->
                            val normalized = raw.ifBlank { "" }
                            update(settings.copy(maxSize = if (normalized == "0") "" else normalized))
                        },
                    )
                    SuperSlide(
                        title = "最大帧率",
                        summary = "--max-fps",
                        value = maxFpsIndex.toFloat(),
                        onValueChange = { value ->
                            val index = value.roundToInt().coerceIn(0, ScrcpyPresets.MaxFPS.lastIndex)
                            val preset = ScrcpyPresets.MaxFPS[index]
                            update(settings.copy(maxFps = if (preset == 0) "" else preset.toString()))
                        },
                        valueRange = 0f..ScrcpyPresets.MaxFPS.lastIndex.toFloat(),
                        steps = (ScrcpyPresets.MaxFPS.size - 2).coerceAtLeast(0),
                        enabled = !sessionStarted,
                        unit = "fps",
                        zeroStateText = "关闭",
                        showUnitWhenZeroState = false,
                        showKeyPoints = true,
                        keyPoints = ScrcpyPresets.MaxFPS.indices.map { it.toFloat() },
                        displayText = settings.maxFps,
                        inputHint = "0 或留空表示关闭",
                        inputInitialValue = settings.maxFps,
                        inputFilter = { it.filter(Char::isDigit) },
                        inputValueRange = 0f..Float.MAX_VALUE,
                        onInputConfirm = { raw ->
                            val normalized = raw.ifBlank { "" }
                            update(settings.copy(maxFps = if (normalized == "0") "" else normalized))
                        },
                    )
                }
            }

            item {
                Card {
                    ArrowPreference(
                        title = "重新获取编码器列表",
                        summary = "--list-encoders",
                        onClick = { refreshEncoders() },
                        enabled = !sessionStarted && sessionPort != null,
                    )
                    MiuixSpinnerPreference(
                        title = "视频编码器",
                        summary = "--video-encoder",
                        options =
                            videoEncoderItems.map { encoderName ->
                                MiuixSpinnerOption(
                                    title = encoderName,
                                    summary = encoderTypeLabel(videoEncoderTypeMap[encoderName]).ifBlank { null },
                                )
                            },
                        selectedIndex = videoEncoderIndex,
                        onSelectedIndexChange = { index ->
                            update(settings.copy(videoEncoder = if (index == 0) "" else videoEncoderItems[index]))
                        },
                        enabled = !sessionStarted,
                    )
                    TextField(
                        state = videoCodecOptionsState,
                        label = "--video-codec-options",
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = fieldModifier(),
                    )
                    MiuixSpinnerPreference(
                        title = "音频编码器",
                        summary = "--audio-encoder",
                        options =
                            audioEncoderItems.map { encoderName ->
                                MiuixSpinnerOption(
                                    title = encoderName,
                                    summary = encoderTypeLabel(audioEncoderTypeMap[encoderName]).ifBlank { null },
                                )
                            },
                        selectedIndex = audioEncoderIndex,
                        onSelectedIndexChange = { index ->
                            update(settings.copy(audioEncoder = if (index == 0) "" else audioEncoderItems[index]))
                        },
                        enabled = !sessionStarted && settings.audioEnabled,
                    )
                    TextField(
                        state = audioCodecOptionsState,
                        label = "--audio-codec-options",
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = fieldModifier(),
                    )
                }
            }

            item {
                Card {
                    GroupLabel("--new-display")
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = UiSpacing.CardContent)
                                .padding(bottom = UiSpacing.CardContent),
                        horizontalArrangement = Arrangement.spacedBy(UiSpacing.Medium),
                    ) {
                        NumericField(
                            value = settings.newDisplayWidth,
                            label = "width",
                            focusManager = focusManager,
                            modifier = Modifier.weight(1f),
                            onValueChange = { update(settings.copy(newDisplayWidth = it)) },
                        )
                        NumericField(
                            value = settings.newDisplayHeight,
                            label = "height",
                            focusManager = focusManager,
                            modifier = Modifier.weight(1f),
                            onValueChange = { update(settings.copy(newDisplayHeight = it)) },
                        )
                        NumericField(
                            value = settings.newDisplayDpi,
                            label = "dpi",
                            focusManager = focusManager,
                            modifier = Modifier.weight(1f),
                            imeAction = ImeAction.Done,
                            onValueChange = { update(settings.copy(newDisplayDpi = it)) },
                        )
                    }
                    SwitchPreference(
                        title = "启用虚拟显示",
                        summary = "仅在启动应用时生效",
                        checked = settings.virtualDisplayEnabled,
                        onCheckedChange = { update(settings.copy(virtualDisplayEnabled = it)) },
                        enabled = !sessionStarted,
                    )
                }
            }

            item {
                Card {
                    GroupLabel("--crop")
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = UiSpacing.CardContent)
                                .padding(bottom = UiSpacing.CardContent),
                        verticalArrangement = Arrangement.spacedBy(UiSpacing.Medium),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(UiSpacing.Medium),
                        ) {
                            NumericField(
                                value = settings.cropWidth,
                                label = "width",
                                focusManager = focusManager,
                                modifier = Modifier.weight(1f),
                                onValueChange = { update(settings.copy(cropWidth = it)) },
                            )
                            NumericField(
                                value = settings.cropHeight,
                                label = "height",
                                focusManager = focusManager,
                                modifier = Modifier.weight(1f),
                                onValueChange = { update(settings.copy(cropHeight = it)) },
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(UiSpacing.Medium),
                        ) {
                            NumericField(
                                value = settings.cropX,
                                label = "x",
                                focusManager = focusManager,
                                modifier = Modifier.weight(1f),
                                onValueChange = { update(settings.copy(cropX = it)) },
                            )
                            NumericField(
                                value = settings.cropY,
                                label = "y",
                                focusManager = focusManager,
                                modifier = Modifier.weight(1f),
                                imeAction = ImeAction.Done,
                                onValueChange = { update(settings.copy(cropY = it)) },
                            )
                        }
                    }
                }
            }

            item {
                Card {
                    TextField(
                        state = customArgumentsState,
                        label = "自定义参数（原样追加）",
                        lineLimits = TextFieldLineLimits.Default,
                        modifier = fieldModifier(),
                    )
                }
            }

            item { Spacer(Modifier.height(UiSpacing.BottomContent)) }
        }
    }
}

/** 卡片内的字段标签。 */
@Composable
private fun GroupLabel(text: String) {
    Text(
        text = text,
        modifier =
            Modifier
                .padding(horizontal = UiSpacing.CardTitle)
                .padding(top = UiSpacing.CardContent, bottom = UiSpacing.FieldLabelBottom),
        fontWeight = FontWeight.Medium,
    )
}

/** 卡片内文本字段的统一外边距。 */
private fun fieldModifier(): Modifier =
    Modifier
        .fillMaxWidth()
        .padding(horizontal = UiSpacing.CardContent)
        .padding(bottom = UiSpacing.CardContent)

/** 只接受数字的文本字段，焦点按 [imeAction] 前进或收起。 */
@Composable
private fun NumericField(
    value: String,
    label: String,
    focusManager: FocusManager,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Next,
    onValueChange: (String) -> Unit,
) {
    val state = rememberAppTextFieldState(value, onValueChange)
    val digitTransformation = remember { appDigitInputTransformation() }
    TextField(
        state = state,
        label = label,
        inputTransformation = digitTransformation,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = imeAction),
        onKeyboardAction = { performDefaultAction ->
            when (imeAction) {
                ImeAction.Next -> focusManager.moveFocus(FocusDirection.Next)
                ImeAction.Done -> focusManager.clearFocus()
                else -> performDefaultAction()
            }
        },
        lineLimits = TextFieldLineLimits.SingleLine,
        modifier = modifier,
    )
}
