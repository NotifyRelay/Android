package com.xzyht.notifyrelay.domain.feature.scrcpy.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * scrcpy 配置。
 *
 * 两端共用一份 JSON 文档与一组存储键，读写在 `:data` 的 `ScrcpySettingsStore`。字段语义按平台无关描述；
 * 平台专属项（可执行文件路径、内置 adb）不属于本结构。
 *
 * 键名改为下划线命名，与旧版逐键键名一致，迁移只在首次读取时执行一次。
 */
@Serializable
data class ScrcpySettings(
    /** 视频编解码器标识，如 `h264`、`h265`、`av1`；空表示由 scrcpy 决定。 */
    @SerialName("video_codec")
    val videoCodec: String = ScrcpyDefaults.VIDEO_CODEC,
    /** 视频编码器 id，如 `c2.android.avc.encoder`；空表示由 scrcpy 决定。 */
    @SerialName("video_encoder")
    val videoEncoder: String = ScrcpyDefaults.VIDEO_ENCODER,
    /** 视频编解码器选项参数，原样传给 scrcpy。 */
    @SerialName("video_codec_options")
    val videoCodecOptions: String = ScrcpyDefaults.VIDEO_CODEC_OPTION,
    /** 视频码率，如 `8.0` 或 `16M`；纯数字按 Mbps 补单位。 */
    @SerialName("video_bitrate")
    val videoBitrate: String = ScrcpyDefaults.VIDEO_BIT_RATE_INPUT,
    /** 最大边像素；空表示不限制。 */
    @SerialName("max_size")
    val maxSize: String = ScrcpyDefaults.MAX_SIZE_INPUT,
    /** 最大帧率；空表示不限制。 */
    @SerialName("max_fps")
    val maxFps: String = ScrcpyDefaults.MAX_FPS_INPUT,
    /** 视频缓冲（毫秒）。 */
    @SerialName("video_buffer")
    val videoBuffer: String = "",
    /** 显示方向下标，见 [ScrcpyOptions.displayOrientations]。 */
    @SerialName("display_orientation")
    val displayOrientation: Int = 0,
    /** 视频来源：`display` 或 `camera`。 */
    @SerialName("video_source")
    val videoSource: String = ScrcpyDefaults.VIDEO_SOURCE_PRESET,
    /** 显示 id；空表示主显示。 */
    @SerialName("display_id")
    val displayId: String = ScrcpyDefaults.DISPLAY_ID,
    /** 摄像头 id。 */
    @SerialName("camera_id")
    val cameraId: String = ScrcpyDefaults.CAMERA_ID,
    /** 摄像头朝向：空表示默认，其余 `front` / `back` / `external`。 */
    @SerialName("camera_facing")
    val cameraFacing: String = ScrcpyDefaults.CAMERA_FACING_PRESET,
    /** 摄像头分辨率预设；`custom` 表示取 [cameraSizeCustom]。 */
    @SerialName("camera_size")
    val cameraSize: String = ScrcpyDefaults.CAMERA_SIZE_PRESET,
    /** 自定义摄像头分辨率。 */
    @SerialName("camera_size_custom")
    val cameraSizeCustom: String = ScrcpyDefaults.CAMERA_SIZE_CUSTOM,
    /** 摄像头宽高比，如 `16:9`。 */
    @SerialName("camera_aspect_ratio")
    val cameraAspectRatio: String = ScrcpyDefaults.CAMERA_AR,
    /** 摄像头帧率。 */
    @SerialName("camera_fps")
    val cameraFps: String = ScrcpyDefaults.CAMERA_FPS,
    /** 高帧率摄像头模式。 */
    @SerialName("camera_high_speed")
    val cameraHighSpeed: Boolean = ScrcpyDefaults.CAMERA_HIGH_SPEED,
    /** 是否转发音频；关闭时以 `--no-audio` 运行。 */
    @SerialName("audio_enabled")
    val audioEnabled: Boolean = ScrcpyDefaults.AUDIO_ENABLED,
    /** 音频编解码器标识，如 `opus`、`aac`、`flac`、`raw`。 */
    @SerialName("audio_codec")
    val audioCodec: String = ScrcpyDefaults.AUDIO_CODEC,
    /** 音频编码器 id；空表示由 scrcpy 决定。 */
    @SerialName("audio_encoder")
    val audioEncoder: String = ScrcpyDefaults.AUDIO_ENCODER,
    /** 音频编解码器选项参数，原样传给 scrcpy。 */
    @SerialName("audio_codec_options")
    val audioCodecOptions: String = ScrcpyDefaults.AUDIO_CODEC_OPTION,
    /** 音频码率，如 `128` 或 `256K`；纯数字按 Kbps 补单位。 */
    @SerialName("audio_bitrate")
    val audioBitrate: String = ScrcpyDefaults.AUDIO_BIT_RATE_INPUT,
    /** 音频缓冲（毫秒）。 */
    @SerialName("audio_buffer")
    val audioBuffer: String = "",
    /** 音频输出缓冲（毫秒）。 */
    @SerialName("audio_output_buffer")
    val audioOutputBuffer: String = "",
    /** 音频来源预设，如 `output`、`playback`、`mic`、`custom`。 */
    @SerialName("audio_source")
    val audioSource: String = ScrcpyDefaults.AUDIO_SOURCE_PRESET,
    /** 自定义音频来源，[audioSource] 为 `custom` 时生效。 */
    @SerialName("audio_source_custom")
    val audioSourceCustom: String = ScrcpyDefaults.AUDIO_SOURCE_CUSTOM,
    /** 设备与本机同时播放（`--audio-dup`）。 */
    @SerialName("audio_dup")
    val audioDup: Boolean = ScrcpyDefaults.AUDIO_DUP,
    /** 仅转发不在本机播放（`--no-audio-playback`）。 */
    @SerialName("audio_playback_disabled")
    val audioPlaybackDisabled: Boolean = ScrcpyDefaults.NO_AUDIO_PLAYBACK,
    /** 音频建立失败时终止会话（`--require-audio`）。 */
    @SerialName("require_audio")
    val requireAudio: Boolean = ScrcpyDefaults.REQUIRE_AUDIO,
    /** 转发麦克风而非设备输出。 */
    @SerialName("forward_microphone")
    val forwardMicrophone: Boolean = false,
    /** 启动后关闭设备屏幕（`--turn-screen-off`）。 */
    @SerialName("screen_off")
    val screenOff: Boolean = ScrcpyDefaults.TURN_SCREEN_OFF,
    /** 禁用控制（`--no-control`）。 */
    @SerialName("no_control")
    val noControl: Boolean = ScrcpyDefaults.NO_CONTROL,
    /** 禁用视频，仅转发音频（`--no-video`）。 */
    @SerialName("no_video")
    val noVideo: Boolean = ScrcpyDefaults.NO_VIDEO,
    /** 物理键盘以 UHID 方式接入（`--keyboard=uhid`）。 */
    @SerialName("physical_keyboard")
    val physicalKeyboard: Boolean = false,
    /** 自定义附加参数，原样追加到命令行。 */
    @SerialName("custom_arguments")
    val customArguments: String = ScrcpyDefaults.CUSTOM_ARGUMENTS,
    /** 裁剪宽度；与高度、偏移同时有效时生效。 */
    @SerialName("crop_width")
    val cropWidth: String = ScrcpyDefaults.CROP_WIDTH,
    /** 裁剪高度。 */
    @SerialName("crop_height")
    val cropHeight: String = ScrcpyDefaults.CROP_HEIGHT,
    /** 裁剪起点 x。 */
    @SerialName("crop_x")
    val cropX: String = ScrcpyDefaults.CROP_X,
    /** 裁剪起点 y。 */
    @SerialName("crop_y")
    val cropY: String = ScrcpyDefaults.CROP_Y,
    /** 虚拟显示宽度；与高度同时有效时写入尺寸段。 */
    @SerialName("new_display_width")
    val newDisplayWidth: String = ScrcpyDefaults.NEW_DISPLAY_WIDTH,
    /** 虚拟显示高度。 */
    @SerialName("new_display_height")
    val newDisplayHeight: String = ScrcpyDefaults.NEW_DISPLAY_HEIGHT,
    /** 虚拟显示 dpi。 */
    @SerialName("new_display_dpi")
    val newDisplayDpi: String = ScrcpyDefaults.NEW_DISPLAY_DPI,
    /** 是否启用虚拟显示；仅在带 `--start-app` 启动应用时生效。 */
    @SerialName("virtual_display_enabled")
    val virtualDisplayEnabled: Boolean = true,
    /** 自定义 scrcpy-server jar 的 URI；空表示使用内置 jar。 */
    @SerialName("custom_server_uri")
    val customServerUri: String? = null,
    /** 设备侧 server jar 路径；空表示使用 [ScrcpyDefaults.SERVER_REMOTE_PATH]。 */
    @SerialName("server_remote_path")
    val serverRemotePath: String = ScrcpyDefaults.SERVER_REMOTE_PATH_INPUT,
    /** 低延迟音频路径。 */
    @SerialName("low_latency")
    val lowLatency: Boolean = ScrcpyDefaults.LOW_LATENCY,
    /** 配对弹窗打开时自动搜索配对端口。 */
    @SerialName("adb_pairing_auto_discover")
    val adbPairingAutoDiscoverOnDialogOpen: Boolean = ScrcpyDefaults.ADB_PAIRING_AUTO_DISCOVER_ON_DIALOG_OPEN,
    /** 自动重连已配对设备。 */
    @SerialName("adb_auto_reconnect_paired_device")
    val adbAutoReconnectPairedDevice: Boolean = ScrcpyDefaults.ADB_AUTO_RECONNECT_PAIRED_DEVICE,
    /** mDNS 局域网发现。 */
    @SerialName("adb_mdns_lan_discovery")
    val adbMdnsLanDiscoveryEnabled: Boolean = ScrcpyDefaults.ADB_MDNS_LAN_DISCOVERY,
    /** 全屏界面显示调试信息（触点数量、分辨率、FPS）。 */
    @SerialName("fullscreen_debug_info")
    val fullscreenDebugInfoEnabled: Boolean = ScrcpyDefaults.FULLSCREEN_DEBUG_INFO,
    /** 全屏页显示虚拟按钮。 */
    @SerialName("show_fullscreen_virtual_buttons")
    val showFullscreenVirtualButtons: Boolean = ScrcpyDefaults.SHOW_FULLSCREEN_VIRTUAL_BUTTONS,
    /** 投屏期间保持本机屏幕常亮。 */
    @SerialName("keep_screen_on_when_streaming")
    val keepScreenOnWhenStreamingEnabled: Boolean = ScrcpyDefaults.KEEP_SCREEN_ON_WHEN_STREAMING,
    /** 虚拟按钮布局，见 [VirtualButtonLayout]。 */
    @SerialName("virtual_buttons_layout")
    val virtualButtonsLayout: String = ScrcpyDefaults.VIRTUAL_BUTTONS_LAYOUT,
    /** 目标设备选择偏好。 */
    @SerialName("device_preference")
    val devicePreference: ScrcpyDevicePreference = ScrcpyDevicePreference.AUTO,
    /** 允许对 USB 设备启用 tcpip 以建立无线 adb。 */
    @SerialName("adb_tcpip_mode")
    val adbTcpipModeEnabled: Boolean = false,
    /** 设备连上时自动建立无线 adb。 */
    @SerialName("adb_auto_connect")
    val adbAutoConnect: Boolean = true,
    /** 启动前若设备锁屏则自动解锁。 */
    @SerialName("unlock_before_launch")
    val unlockBeforeLaunch: Boolean = false,
    /** 解锁密码缓存分钟数；0 表示每次都要输入。 */
    @SerialName("unlock_timeout")
    val unlockTimeout: Int = 0,
    /** 解锁命令序列，每行一条 adb shell 命令；`%pwd%` 替换为输入的密码。 */
    @SerialName("unlock_commands")
    val unlockCommands: String = "",
)

/** 目标设备选择偏好。 */
@Serializable
enum class ScrcpyDevicePreference {
    /** 自动：优先 USB，其次无线。 */
    @SerialName("auto")
    AUTO,

    /** 优先 USB。 */
    @SerialName("usb")
    USB,

    /** 优先无线。 */
    @SerialName("tcpip")
    TCPIP,

    /** 每次询问；无设备选择弹窗的平台按自动处理。 */
    @SerialName("ask_every_time")
    ASK_EVERY_TIME,
}
