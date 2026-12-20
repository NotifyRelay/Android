package com.xzyht.notifyrelay.shared.ui.pages.scrcpy

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpyOptions
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpySettings
import com.xzyht.notifyrelay.shared.ui.common.layout.SectionSmallTitle
import com.xzyht.notifyrelay.shared.ui.common.layout.SuperSlide
import com.xzyht.notifyrelay.shared.ui.common.preference.MiuixSpinnerOption
import com.xzyht.notifyrelay.shared.ui.common.preference.MiuixSpinnerPreference
import com.xzyht.notifyrelay.shared.ui.common.theme.UiSpacing
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ScreenMirroring
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.LocalContentColor
import kotlin.math.roundToInt

/**
 * 投屏参数面板：音频、码率、编码与启动入口。
 *
 * 会话进行中只能停止，不能改参数。
 *
 * @param settings 当前配置
 * @param onSettingsChange 配置变更
 * @param audioSupported 设备是否支持音频转发
 * @param busy 是否忙
 * @param sessionStarted 会话是否进行中
 * @param onOpenAdvanced 打开高级参数页
 * @param hasFullscreen 平台是否提供全屏控制页；否时启动按钮直接开始会话
 * @param onOpenFullscreen 启动全屏控制
 * @param onStartSession 直接开始会话；仅 [hasFullscreen] 为 false 时使用
 * @param onStop 停止会话
 */
@Composable
fun ScrcpyConfigPanel(
    settings: ScrcpySettings,
    onSettingsChange: (ScrcpySettings) -> Unit,
    audioSupported: Boolean,
    busy: Boolean,
    sessionStarted: Boolean,
    onOpenAdvanced: () -> Unit,
    hasFullscreen: Boolean,
    onOpenFullscreen: () -> Unit,
    onStartSession: () -> Unit,
    onStop: () -> Unit,
) {
    val videoCodecItems = remember { ScrcpyOptions.videoCodecs.map { ScrcpyOptions.videoCodecLabels[it] ?: it } }
    val audioCodecItems = remember { ScrcpyOptions.audioCodecs.map { ScrcpyOptions.audioCodecLabels[it] ?: it } }
    val videoCodecIndex = ScrcpyOptions.videoCodecs.indexOf(settings.videoCodec).coerceAtLeast(0)
    val audioCodecIndex = ScrcpyOptions.audioCodecs.indexOf(settings.audioCodec).coerceAtLeast(0)
    val bitrate = settings.videoBitrate.toFloatOrNull() ?: 8f
    val audioBitrate = settings.audioBitrate.toFloatOrNull() ?: 128f

    SectionSmallTitle("Scrcpy")
    Card {
        SwitchPreference(
            title = "音频转发",
            summary = "转发设备音频到本机（Android 11+）",
            checked = settings.audioEnabled,
            onCheckedChange = { onSettingsChange(settings.copy(audioEnabled = it)) },
            enabled = !sessionStarted && audioSupported,
        )
        MiuixSpinnerPreference(
            title = "音频编码",
            summary = "--audio-codec",
            options = audioCodecItems.map { MiuixSpinnerOption(title = it) },
            selectedIndex = audioCodecIndex,
            onSelectedIndexChange = { onSettingsChange(settings.copy(audioCodec = ScrcpyOptions.audioCodecs[it])) },
            enabled = !sessionStarted && settings.audioEnabled,
        )
        if (settings.audioEnabled && (settings.audioCodec == "opus" || settings.audioCodec == "aac")) {
            SuperSlide(
                title = "音频码率",
                summary = "--audio-bit-rate",
                value = audioBitrate,
                onValueChange = { onSettingsChange(settings.copy(audioBitrate = it.roundToInt().toString())) },
                valueRange = 32f..384f,
                steps = 10,
                enabled = !sessionStarted,
                unit = "Kbps",
                displayFormatter = { it.roundToInt().toString() },
                inputInitialValue = audioBitrate.roundToInt().toString(),
                inputFilter = { it.filter(Char::isDigit) },
                inputValueRange = 1f..Float.MAX_VALUE,
                onInputConfirm = { raw ->
                    raw.toIntOrNull()?.takeIf { it > 0 }?.let {
                        onSettingsChange(settings.copy(audioBitrate = it.toString()))
                    }
                },
            )
        }
        MiuixSpinnerPreference(
            title = "视频编码",
            summary = "--video-codec",
            options = videoCodecItems.map { MiuixSpinnerOption(title = it) },
            selectedIndex = videoCodecIndex,
            onSelectedIndexChange = { onSettingsChange(settings.copy(videoCodec = ScrcpyOptions.videoCodecs[it])) },
            enabled = !sessionStarted,
        )
        SuperSlide(
            title = "视频码率",
            summary = "--video-bit-rate",
            value = bitrate,
            onValueChange = { onSettingsChange(settings.copy(videoBitrate = formatBitrate(it))) },
            valueRange = 0.1f..40f,
            steps = 399,
            enabled = !sessionStarted,
            unit = "Mbps",
            displayFormatter = { formatBitrate(it) },
            inputInitialValue = formatBitrate(bitrate),
            inputFilter = { text ->
                var dotUsed = false
                text.filter { ch ->
                    when {
                        ch.isDigit() -> true
                        ch == '.' && !dotUsed -> {
                            dotUsed = true
                            true
                        }

                        else -> false
                    }
                }
            },
            inputValueRange = 0.1f..Float.MAX_VALUE,
            onInputConfirm = { raw ->
                raw.toFloatOrNull()?.let {
                    onSettingsChange(settings.copy(videoBitrate = formatBitrate(it.coerceIn(0.1f, 40f))))
                }
            },
        )
        ArrowPreference(
            title = "高级参数",
            summary = "更多 scrcpy 启动参数",
            onClick = onOpenAdvanced,
            enabled = !sessionStarted,
        )
        if (sessionStarted) {
            TextButton(
                text = "停止",
                onClick = onStop,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().padding(horizontal = UiSpacing.CardContent, vertical = UiSpacing.CardContent),
            )
        } else {
            Button(
                onClick = if (hasFullscreen) onOpenFullscreen else onStartSession,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().padding(horizontal = UiSpacing.CardContent, vertical = UiSpacing.CardContent),
            ) {
                Symbol(
                    symbol = MiuixIcons.Symbol.ScreenMirroring,
                    contentDescription = null,
                    tint = LocalContentColor.current,
                )
                Spacer(Modifier.width(UiSpacing.SectionTitleBottom))
                Text(if (hasFullscreen) "全屏启动" else "启动投屏")
            }
        }
    }
}

/** 码率格式化：最多保留一位小数，整数不输出小数点。 */
private fun formatBitrate(value: Float): String {
    val rounded = (value * 10f).roundToInt() / 10f
    return if (rounded == rounded.toInt().toFloat()) rounded.toInt().toString() else rounded.toString()
}
