package com.xzyht.notifyrelay.shared.ui.pages.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.media.AudioOperationResult
import com.xzyht.notifyrelay.domain.feature.media.AudioRelayPort
import com.xzyht.notifyrelay.domain.feature.media.AudioRelayPortRegistry
import com.xzyht.notifyrelay.domain.feature.media.LOCAL_SESSION_KEY
import com.xzyht.notifyrelay.domain.feature.media.MediaControlAction
import com.xzyht.notifyrelay.domain.feature.media.MediaControlPortRegistry
import com.xzyht.notifyrelay.domain.feature.media.MediaMessageReceiveMode
import com.xzyht.notifyrelay.domain.feature.media.MiPlayAudioPortRegistry
import com.xzyht.notifyrelay.domain.feature.media.MiPlayControlAction
import com.xzyht.notifyrelay.domain.feature.media.MiPlayDeviceKind
import com.xzyht.notifyrelay.domain.feature.media.MiPlayPhase
import com.xzyht.notifyrelay.domain.feature.media.MiPlayProtocol
import com.xzyht.notifyrelay.domain.feature.media.MiPlayReceiverInfo
import com.xzyht.notifyrelay.domain.feature.media.MiPlayReceiverStage
import com.xzyht.notifyrelay.domain.feature.media.MiPlayState
import com.xzyht.notifyrelay.shared.feature.device.viewmodel.LocalDevicePortsProvider
import com.xzyht.notifyrelay.shared.platform.port.system.LocalPreferencePort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalToastPort
import com.xzyht.notifyrelay.shared.ui.common.preference.MiuixSpinnerPreference
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.GlobalSelectedDeviceHolder
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.LocalNavTransitionRunning
import com.xzyht.notifyrelay.superislandui.island.model.component.MediaProgress
import com.xzyht.notifyrelay.superislandui.island.model.core.ParamV2
import com.xzyht.notifyrelay.superislandui.ui.island.big.SuperIslandTemplateCompose
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 音乐控制功能页面
 */
@Composable
fun MusicControlPage() {
    val prefPort = LocalPreferencePort.current ?: error("LocalPreferencePort 未提供")
    val miplayPort = MiPlayAudioPortRegistry.current ?: error("MiPlayAudioPort 未注册")
    val audioPort = AudioRelayPortRegistry.current ?: error("AudioRelayPort 未注册")
    val mediaPort = MediaControlPortRegistry.current ?: error("MediaControlPort 未注册")
    val devicePortsProvider = LocalDevicePortsProvider.current ?: error("LocalDevicePortsProvider 未提供")
    val deviceManager = remember(devicePortsProvider) { devicePortsProvider.admin() }
    val miplayState by miplayPort.updates.collectAsState()
    val deviceMap: Map<String, Pair<DeviceInfo, Boolean>> by deviceManager.devices.collectAsState(initial = emptyMap())

    val colorScheme = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles
    val transitionRunning = LocalNavTransitionRunning.current

    // 响应全局设备选中状态
    val selectedDeviceObj by GlobalSelectedDeviceHolder.current()
    val selectedDevice = selectedDeviceObj
    val knownDevicesByIp =
        remember(deviceMap) {
            deviceMap.values
                .map { it.first }
                .filter { it.ip.isNotBlank() }
                .associateBy { it.ip }
        }

    // 滚动状态
    val scrollState = rememberScrollState()

    var mediaMessageReceiveMode by remember {
        mutableStateOf(mediaPort.receiveMode())
    }

    // 胶囊歌词开关状态
    var capsuleLyricsEnabled by remember { mutableStateOf(prefPort.getBoolean("capsule_lyrics_enabled")) }

    // 发送媒体通知到对端
    var sendMediaNotificationsEnabled by remember { mutableStateOf(prefPort.getBoolean("send_media_notifications_enabled", true)) }
    // 音频转发方式（0: scrcpy, 1: MiPlay 局域网音频）
    var audioRelayMode by remember { mutableStateOf(prefPort.getInt("audio_relay_mode", 0)) }

    LaunchedEffect(Unit) {
        while (isActive) {
            miplayPort.refresh()
            delay(500)
        }
    }

    LaunchedEffect(audioRelayMode, miplayState.phase) {
        if (audioRelayMode == 1) {
            if (miplayPort.canSend && miplayState.phase == MiPlayPhase.IDLE) {
                miplayPort.startDiscovery()
                miplayPort.refresh()
            }
        } else if (miplayState.phase == MiPlayPhase.DISCOVERING) {
            miplayPort.stopDiscovery()
            miplayPort.refresh()
        }
    }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val toastPort = LocalToastPort.current
        // 标题
        Text(
            text = "音乐控制",
            style = textStyles.title1,
            color = colorScheme.onSurface,
        )

        // 说明文本
        Text(
            text = "管理局域网 MiPlay、AirPlay 与 DLNA 音频投送、接收与媒体控制",
            style = textStyles.body2,
            color = colorScheme.onSurfaceSecondary,
        )

        // 显示当前选中的设备
        Text(
            text = "当前选中设备: ${selectedDevice?.displayName ?: "本机"}",
            style = textStyles.body1,
            color = colorScheme.onSurface,
        )

        MiuixSpinnerPreference(
            title = "音频转发方式",
            summary = "scrcpy 经 ADB 转发；MiPlay 使用局域网音频协议",
            items = listOf("scrcpy（默认）", "MiPlay（局域网音频）"),
            selectedIndex = audioRelayMode,
            onSelectedIndexChange = { index ->
                audioRelayMode = index
                prefPort.putInt("audio_relay_mode", index)
            },
        )
        if (audioRelayMode == 0) {
            AudioRelaySection(selectedDevice, audioPort)
        } else {
            MiPlayAudioSection(miplayState, miplayPort, selectedDevice, knownDevicesByIp)
        }

        MiuixSpinnerPreference(
            title = "接收媒体消息",
            summary = "接收远端设备媒体播放信息并以超级岛形式显示",
            items =
                listOf(
                    "开",
                    "关",
                    "仅音频时开",
                ),
            selectedIndex =
                when (mediaMessageReceiveMode) {
                    MediaMessageReceiveMode.On -> 0
                    MediaMessageReceiveMode.Off -> 1
                    MediaMessageReceiveMode.AudioOnly -> 2
                },
            onSelectedIndexChange = { index ->
                val mode =
                    when (index) {
                        1 -> MediaMessageReceiveMode.Off
                        2 -> MediaMessageReceiveMode.AudioOnly
                        else -> MediaMessageReceiveMode.On
                    }
                mediaMessageReceiveMode = mode
                mediaPort.setReceiveMode(mode)
            },
        )

        // 胶囊歌词开关
        SwitchPreference(
            title = "启用胶囊歌词",
            summary = "接收本机媒体播放信息并以超级岛形式显示",
            checked = capsuleLyricsEnabled,
            onCheckedChange = { enabled ->
                capsuleLyricsEnabled = enabled
                prefPort.putBoolean("capsule_lyrics_enabled", enabled)
            },
        )

        // 发送媒体通知到对端
        SwitchPreference(
            title = "发送媒体通知到它端",
            summary = "关闭后不再发送媒体通知到对端",
            checked = sendMediaNotificationsEnabled,
            onCheckedChange = { enabled ->
                sendMediaNotificationsEnabled = enabled
                prefPort.putBoolean("send_media_notifications_enabled", enabled)
            },
        )

        // 歌词分割模式设置
        var lyricsSplitMode by remember { mutableStateOf(prefPort.getInt("lyrics_split_mode", 0)) }

        MiuixSpinnerPreference(
            title = "歌词分割模式",
            summary = "默认：平板时不分割，手机时分割",
            items =
                listOf(
                    "默认",
                    "分割",
                    "不分割",
                ),
            selectedIndex = lyricsSplitMode,
            onSelectedIndexChange = { index ->
                lyricsSplitMode = index
                prefPort.putInt("lyrics_split_mode", index)
            },
        )

        // 媒体卡：直接使用 :superislandui 的公共模板总装（媒体大岛），
        // 卡片表面、圆角与四周留白由公共宿主统一给出，页面不再自绘包装。
        // 会话按「选中设备」各自取用，避免多台设备的媒体状态互相覆盖。
        val allSessions by mediaPort.sessionsFlow().collectAsState()
        val sessionSnapshot = allSessions[selectedDevice?.uuid ?: LOCAL_SESSION_KEY]
        val deviceName = selectedDevice?.displayName ?: "本机"
        // 无会话时仍保留媒体块，以「暂无正在播放」占位，避免区域塌陷
        val mediaTitle = sessionSnapshot?.title.orEmpty().ifBlank { "暂无正在播放" }
        val mediaArtist = sessionSnapshot?.artist.orEmpty()
        // 按快照记忆：重启会话对象或重建映射会让媒体卡内的进度时钟反复重置
        val mediaCoverMap =
            remember(sessionSnapshot) {
                sessionSnapshot?.coverUrl?.let { mapOf("miuix.focus.pic_cover" to it) }
            }
        val mediaProgress =
            remember(sessionSnapshot) {
                sessionSnapshot?.let { snapshot ->
                    MediaProgress(
                        positionMs = snapshot.positionMs ?: 0L,
                        durationMs = snapshot.durationMs ?: 0L,
                        isPlaying = snapshot.isPlaying,
                        sampledAtMs = snapshot.sampledAtMs,
                    )
                }
            }
        val mediaParamV2 = remember { ParamV2(business = "media") }

        SuperIslandTemplateCompose(
            paramV2 = mediaParamV2,
            picMap = mediaCoverMap,
            fallbackTitle = mediaTitle,
            fallbackContent = mediaArtist,
            mediaAppName = deviceName,
            mediaProgress = mediaProgress,
            titleScrollEnabled = !transitionRunning,
            onPlayPause = {
                if (selectedDevice == null) mediaPort.localControl(MediaControlAction.PLAY_PAUSE) else mediaPort.sendToRemote(selectedDevice, MediaControlAction.PLAY_PAUSE)
            },
            onPrevious = {
                if (selectedDevice == null) mediaPort.localControl(MediaControlAction.PREVIOUS) else mediaPort.sendToRemote(selectedDevice, MediaControlAction.PREVIOUS)
            },
            onNext = {
                if (selectedDevice == null) mediaPort.localControl(MediaControlAction.NEXT) else mediaPort.sendToRemote(selectedDevice, MediaControlAction.NEXT)
            },
        )

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun AudioRelaySection(
    selectedDevice: DeviceInfo?,
    audioPort: AudioRelayPort,
) {
    val toastPort = LocalToastPort.current
    val colorScheme = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles
    Text(
        text = "音频转发",
        style = textStyles.title2,
        color = colorScheme.onSurface,
    )
    Text(
        text = "与选中设备进行 scrcpy 音频转发",
        style = textStyles.body2,
        color = colorScheme.onSurfaceSecondary,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            onClick = {
                if (selectedDevice == null) {
                    toastPort.short("当前选中的是本机，无法发送本端音频")
                    return@Button
                }
                toastPort.short(audioPort.requestSendAudio(selectedDevice).message())
            },
            modifier = Modifier.weight(1f),
        ) {
            Text("发送本端音频到对端")
        }
        Button(
            onClick = {
                if (selectedDevice == null) {
                    toastPort.short("当前选中的是本机，无法播放对端音频")
                    return@Button
                }
                toastPort.short(audioPort.requestReceiveAudio(selectedDevice).message())
            },
            modifier = Modifier.weight(1f),
        ) {
            Text("播放对端音频")
        }
    }
    Button(
        onClick = {
            audioPort.stopAudio()
            toastPort.short("已停止音频转发")
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("停止音频转发")
    }
}

private fun AudioOperationResult.message(): String =
    when (this) {
        is AudioOperationResult.Success -> message
        is AudioOperationResult.Failure -> message
    }

@Composable
private fun MiPlayAudioSection(
    state: MiPlayState,
    port: com.xzyht.notifyrelay.domain.feature.media.MiPlayAudioPort,
    selectedDevice: DeviceInfo?,
    knownDevicesByIp: Map<String, DeviceInfo>,
) {
    val toastPort = LocalToastPort.current
    val colorScheme = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles
    var chosenTargetId by remember { mutableStateOf<String?>(null) }
    val orderedDevices =
        state.devices.sortedBy { device ->
            when {
                selectedDevice?.ip == device.ip -> 0
                knownDevicesByIp.containsKey(device.ip) -> 1
                else -> 2
            }
        }
    val defaultTargetId = selectedDevice?.ip?.let { ip -> state.devices.firstOrNull { it.ip == ip }?.id }
    val selectedTargetId = chosenTargetId?.takeIf { id -> state.devices.any { it.id == id } } ?: defaultTargetId
    val receiverActive =
        state.phase == MiPlayPhase.RECEIVING ||
            (state.receiver != null && (state.phase == MiPlayPhase.CONNECTING || state.phase == MiPlayPhase.STOPPING))
    Text(
        text = "局域网音频",
        style = textStyles.title2,
        color = colorScheme.onSurface,
    )
    Text(
        text = "发现并投送本机音频到 MiPlay 或 DLNA 设备，或把本机注册为音频接收端。",
        style = textStyles.body2,
        color = colorScheme.onSurfaceSecondary,
    )
    if (state.phase == MiPlayPhase.DISCOVERING) {
        Text(
            text = if (state.devices.isEmpty()) "正在发现音频设备..." else "选择音频投送目标",
            style = textStyles.body1,
            color = colorScheme.onSurface,
        )
        orderedDevices.forEach { device ->
            val known = knownDevicesByIp[device.ip]
            val sourceLabel = if (known != null) "设备列表" else "其他兼容设备"
            RadioButtonPreference(
                title = known?.displayName ?: device.name,
                summary = sourceLabel + " · " + miPlayProtocolLabel(device.protocol) + " · " + miPlayDeviceKindLabel(device.kind) + " · " + device.ip,
                selected = device.id == selectedTargetId,
                onClick = { chosenTargetId = device.id },
            )
        }
        if (orderedDevices.isNotEmpty()) {
            val selectedTarget = orderedDevices.firstOrNull { it.id == selectedTargetId }
            if (selectedTarget == null) {
                val hint =
                    selectedDevice?.let { "设备列表选中的 " + it.displayName + " 不在可投送设备中，请选择投送目标" }
                        ?: "未在设备列表选择设备，请选择投送目标"
                Text(hint, style = textStyles.body2, color = colorScheme.onSurfaceSecondary)
            }
            Button(
                onClick = {
                    selectedTarget?.let { target ->
                        port.startSend(target.id)?.let { toastPort.short(it) }
                        port.refresh()
                    }
                },
                enabled = selectedTarget != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("投送")
            }
        }
        Button(
            onClick = {
                port.stopDiscovery()
                port.refresh()
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("停止发现")
        }
    } else if (state.phase == MiPlayPhase.STREAMING) {
        val format = state.format
        Text(
            text = "正在投送本机音频" + (format?.let { "（" + it.codec + " / " + it.sampleRate + "Hz）" } ?: ""),
            style = textStyles.body1,
            color = colorScheme.onSurface,
        )
        Button(
            onClick = {
                port.stopSend()
                port.refresh()
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("停止投送")
        }
    } else {
        if (state.phase == MiPlayPhase.CONNECTING && !receiverActive) {
            Text("正在准备音频投送会话...", style = textStyles.body2, color = colorScheme.onSurfaceSecondary)
        }
        if (state.phase == MiPlayPhase.STOPPING) {
            Text("正在停止音频会话...", style = textStyles.body2, color = colorScheme.onSurfaceSecondary)
        }
        if (state.phase == MiPlayPhase.IDLE || state.phase == MiPlayPhase.ERROR) {
            Button(
                onClick = {
                    port.startDiscovery()
                    port.refresh()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (port.canSend) "发现音频设备" else "当前平台不支持音频投送")
            }
        }
    }
    if (state.lastError != null) {
        Text(
            text = "最近错误：" + state.lastError,
            style = textStyles.body2,
            color = colorScheme.error,
        )
    }
    SwitchPreference(
        title = "作为音频接收端",
        summary =
            when {
                !port.canReceive -> "当前平台不支持音频接收端"
                receiverActive -> "正在局域网广播 MiPlay、AirPlay 与 DLNA，同一地址优先 MiPlay"
                else -> "开启后可在局域网内接收 MiPlay、AirPlay 与 DLNA 音频"
            },
        checked = receiverActive,
        onCheckedChange = { enabled ->
            if (enabled) {
                if (!port.canReceive) {
                    toastPort.short("当前平台不支持音频接收端")
                } else {
                    port.startReceive()?.let { toastPort.short(it) }
                }
            } else {
                port.stopReceive()
            }
            port.refresh()
        },
    )
    state.receiver?.let { receiver ->
        if (state.phase == MiPlayPhase.RECEIVING || state.phase == MiPlayPhase.CONNECTING || state.phase == MiPlayPhase.STOPPING) {
            MiPlayReceiverPanel(receiver, port, state.phase)
        }
    }
}

@Composable
private fun MiPlayReceiverPanel(
    receiver: MiPlayReceiverInfo,
    port: com.xzyht.notifyrelay.domain.feature.media.MiPlayAudioPort,
    phase: MiPlayPhase,
) {
    val toastPort = LocalToastPort.current
    val textStyles = MiuixTheme.textStyles
    Text(
        text = miPlayReceiverProtocolLabel(receiver.protocol) + " · " + miPlayStageLabel(receiver, phase),
        style = textStyles.body1,
        color = MiuixTheme.colorScheme.onSurface,
    )
    receiver.sourceName?.let {
        Text("来源：" + it, style = textStyles.body2, color = MiuixTheme.colorScheme.onSurfaceSecondary)
    }
    val title = receiver.title
    if (!title.isNullOrBlank()) {
        val subtitle = listOfNotNull(receiver.artist?.takeIf { it.isNotBlank() }, receiver.album?.takeIf { it.isNotBlank() }).joinToString(" · ")
        Text("正在播放：" + title, style = textStyles.body1, color = MiuixTheme.colorScheme.onSurface)
        if (subtitle.isNotEmpty()) {
            Text(subtitle, style = textStyles.body2, color = MiuixTheme.colorScheme.onSurfaceSecondary)
        }
    }
    if (receiver.playable) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(onClick = {
                port.control(if (receiver.playing) MiPlayControlAction.PAUSE else MiPlayControlAction.RESUME)?.let { toastPort.short(it) }
                port.refresh()
            }, modifier = Modifier.weight(1f)) {
                Text(if (receiver.playing) "暂停" else "播放")
            }
            Button(onClick = {
                port.control(MiPlayControlAction.PREVIOUS)?.let { toastPort.short(it) }
                port.refresh()
            }, modifier = Modifier.weight(1f)) {
                Text("上一首")
            }
            Button(onClick = {
                port.control(MiPlayControlAction.NEXT)?.let { toastPort.short(it) }
                port.refresh()
            }, modifier = Modifier.weight(1f)) {
                Text("下一首")
            }
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(onClick = {
            port.setReceiveVolume((receiver.volume - 10).coerceAtLeast(0))?.let { toastPort.short(it) }
            port.refresh()
        }, modifier = Modifier.weight(1f)) {
            Text("音量 -")
        }
        Text(
            text = "音量 " + receiver.volume,
            style = textStyles.body1,
            color = MiuixTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 8.dp),
        )
        Button(onClick = {
            port.setReceiveVolume((receiver.volume + 10).coerceAtMost(100))?.let { toastPort.short(it) }
            port.refresh()
        }, modifier = Modifier.weight(1f)) {
            Text("音量 +")
        }
    }
}

private fun miPlayDeviceKindLabel(kind: MiPlayDeviceKind): String =
    when (kind) {
        MiPlayDeviceKind.SPEAKER -> "音箱"
        MiPlayDeviceKind.TELEVISION -> "电视"
        MiPlayDeviceKind.DISPLAY_SPEAKER -> "带屏音箱"
        MiPlayDeviceKind.TABLET -> "平板"
        MiPlayDeviceKind.VEHICLE -> "车机"
        MiPlayDeviceKind.RENDERER -> "DLNA 渲染器"
        MiPlayDeviceKind.UNKNOWN -> "音频设备"
    }

private fun miPlayProtocolLabel(protocol: MiPlayProtocol): String =
    when (protocol) {
        MiPlayProtocol.DLNA -> "DLNA"
        MiPlayProtocol.MIPLAY, MiPlayProtocol.MI_CONNECT -> "MiPlay"
        MiPlayProtocol.AIRPLAY -> "AirPlay"
        MiPlayProtocol.UNKNOWN -> "音频设备"
    }

private fun miPlayReceiverProtocolLabel(protocol: MiPlayProtocol): String =
    when (protocol) {
        MiPlayProtocol.MIPLAY -> "MiPlay"
        MiPlayProtocol.AIRPLAY -> "AirPlay"
        MiPlayProtocol.DLNA -> "DLNA"
        MiPlayProtocol.MI_CONNECT, MiPlayProtocol.UNKNOWN -> "MiPlay / AirPlay / DLNA"
    }

private fun miPlayStageLabel(
    receiver: MiPlayReceiverInfo,
    phase: MiPlayPhase,
): String =
    when {
        phase == MiPlayPhase.STOPPING -> "正在停止接收"
        phase == MiPlayPhase.CONNECTING -> "正在启动音频接收端"
        receiver.playing -> "正在播放"
        receiver.stage == MiPlayReceiverStage.RECEIVER_READY -> "等待投送"
        receiver.stage == MiPlayReceiverStage.TRANSPORT_CONNECTED -> "已建立连接，等待媒体会话"
        receiver.stage == MiPlayReceiverStage.SECURE_CHANNEL_ESTABLISHED -> "已建立安全通道，等待媒体会话"
        receiver.stage == MiPlayReceiverStage.IDENTITY_EXCHANGED -> "已交换设备信息，等待媒体会话"
        receiver.stage == MiPlayReceiverStage.CAPABILITIES_EXCHANGED -> "已交换能力，等待媒体会话"
        receiver.stage == MiPlayReceiverStage.MEDIA_SESSION_ESTABLISHED -> "媒体会话已建立"
        receiver.stage == MiPlayReceiverStage.TRANSPORT_DISCONNECTED -> "投送端已断开，等待新的投送"
        else -> "音频接收端运行中"
    }
