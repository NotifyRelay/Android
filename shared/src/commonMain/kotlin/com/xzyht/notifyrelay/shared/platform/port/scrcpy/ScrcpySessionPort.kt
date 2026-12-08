package com.xzyht.notifyrelay.shared.platform.port.scrcpy

import androidx.compose.runtime.staticCompositionLocalOf
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpySettings

/** 设备端点。 */
data class ScrcpyEndpoint(
    val host: String,
    val port: Int,
)

/**
 * 当前投屏会话的快照。
 *
 * @param deviceName 设备显示名
 * @param width 画面宽度（像素）
 * @param height 画面高度（像素）
 * @param codecLabel 编解码器显示名；未知时为空串
 */
data class ScrcpySessionSnapshot(
    val deviceName: String,
    val width: Int,
    val height: Int,
    val codecLabel: String,
)

/**
 * 已建立 adb 连接的设备。
 *
 * @param label 展示名，优先取设备型号
 * @param endpoint 连接端点
 */
data class ScrcpyConnectedTarget(
    val label: String,
    val endpoint: ScrcpyEndpoint,
)

/** 视频与音频编码器列表，以及各自的硬件/软件标记。 */
data class ScrcpyEncoderLists(
    val videoEncoders: List<String> = emptyList(),
    val audioEncoders: List<String> = emptyList(),
    val videoEncoderTypes: Map<String, String> = emptyMap(),
    val audioEncoderTypes: Map<String, String> = emptyMap(),
)

/**
 * 已连接设备提供的能力。
 *
 * @param supportsAudio 是否支持音频转发（Android 11 及以上）
 * @param supportsCamera 是否支持摄像头镜像（Android 12 及以上）
 * @param model 设备型号
 */
data class ScrcpyDeviceCapabilities(
    val supportsAudio: Boolean,
    val supportsCamera: Boolean,
    val model: String,
) {
    companion object {
        /** 音频转发的最低 Android API。 */
        private const val AUDIO_MIN_SDK = 30

        /** 摄像头镜像的最低 Android API。 */
        private const val CAMERA_MIN_SDK = 31

        /**
         * 按设备型号与 Android API 推导能力。
         *
         * 两端都要从型号与 sdk 组装同一个值，阈值判断只在这里定义一次，
         * 避免 Android 与桌面端各写一份且阈值不一致。
         *
         * @param model 设备型号。
         * @param sdkInt 设备的 Android API 级别。
         * @returns 按 API 级别推导出的能力。
         */
        fun of(
            model: String,
            sdkInt: Int,
        ): ScrcpyDeviceCapabilities =
            ScrcpyDeviceCapabilities(
                supportsAudio = sdkInt >= AUDIO_MIN_SDK,
                supportsCamera = sdkInt >= CAMERA_MIN_SDK,
                model = model,
            )
    }
}

/**
 * 投屏会话与 ADB 控制端口。
 *
 * 页面经此连接设备、配对、启停会话、刷新设备提供的编码器与摄像头尺寸列表，
 * 以及跳转全屏控制页与创建桌面快捷方式。实现由平台侧提供。
 *
 * 所有网络与原生操作均为挂起函数：实现须自行切到工作线程，调用方在组合作用域内直接调用。
 */
interface ScrcpySessionPort {
    /** 连接 adb 端点；失败返回 false，不抛异常。 */
    suspend fun connect(endpoint: ScrcpyEndpoint): Boolean

    /** 断开当前 adb 连接。 */
    suspend fun disconnect()

    /** 当前 adb 是否已连接。 */
    suspend fun isAdbConnected(): Boolean

    /** 连接可用性巡检：已连接且对端可响应时返回 true。 */
    suspend fun keepAlive(): Boolean

    /** 搜索无线调试的配对端口；未发现时返回 null。 */
    suspend fun discoverPairingPort(includeLanDevices: Boolean): ScrcpyEndpoint?

    /** 搜索无线调试的连接端口；未发现时返回 null。 */
    suspend fun discoverConnectPort(includeLanDevices: Boolean): ScrcpyEndpoint?

    /** 用配对码配对；成功返回 true。 */
    suspend fun pair(
        host: String,
        port: Int,
        code: String,
    ): Boolean

    /** 已连接设备的型号与能力；未连接时返回 null。 */
    suspend fun deviceCapabilities(): ScrcpyDeviceCapabilities?

    /** 当前已建立 adb 连接的设备列表；无连接时为空。 */
    suspend fun connectedTargets(): List<ScrcpyConnectedTarget> = emptyList()

    /** 启动投屏会话；返回 false 表示启动失败。 */
    fun startSession(settings: ScrcpySettings): Boolean

    /** 停止投屏会话。 */
    fun stopSession()

    /** 会话是否正在运行。 */
    fun isSessionRunning(): Boolean

    /** 会话快照；未运行时返回 null。 */
    fun sessionSnapshot(): ScrcpySessionSnapshot?

    /** 注册画面尺寸变化监听。 */
    fun addVideoSizeListener(listener: (Int, Int) -> Unit) {}

    /** 注销画面尺寸变化监听。 */
    fun removeVideoSizeListener(listener: (Int, Int) -> Unit) {}

    /** 刷新设备提供的编码器列表；失败时抛异常，由页面展示。 */
    suspend fun listEncoders(): ScrcpyEncoderLists

    /** 刷新设备提供的摄像头尺寸列表；失败时抛异常，由页面展示。 */
    suspend fun listCameraSizes(): List<String>

    /** 平台是否提供全屏控制页；false 时界面直接经 [startSession] 启动会话。 */
    fun hasFullscreen(): Boolean = false

    /** 打开全屏控制页。 */
    fun openFullscreen(
        endpoint: ScrcpyEndpoint,
        deviceName: String,
        settings: ScrcpySettings,
    ) {}

    /** 为设备创建桌面快捷方式；返回是否成功。 */
    fun createPinnedShortcut(
        endpoint: ScrcpyEndpoint,
        deviceName: String,
    ): Boolean = false
}

/** 由宿主提供实现。 */
val LocalScrcpySessionPort = staticCompositionLocalOf<ScrcpySessionPort?> { null }
