package com.xzyht.notifyrelay.port.scrcpy

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpyDefaults
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpySettings
import com.xzyht.notifyrelay.feature.scrcpy.ScrcpyFullscreenActivity
import com.xzyht.notifyrelay.feature.scrcpy.ScrcpyShortcuts
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.LocalScrcpySessionPort
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.LocalScrcpySettingsPort
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.ScrcpyConnectedTarget
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.ScrcpyDeviceCapabilities
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.ScrcpyEncoderLists
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.ScrcpyEndpoint
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.ScrcpySessionPort
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.ScrcpySessionSnapshot
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.GlobalSelectedDeviceHolder
import io.github.miuzarte.scrcpyforandroid.NativeCoreFacade
import io.github.miuzarte.scrcpyforandroid.nativecore.NativeAdbService
import io.github.miuzarte.scrcpyforandroid.scrcpy.Scrcpy
import io.github.miuzarte.scrcpyforandroid.services.fetchConnectedDeviceInfo
import io.github.miuzarte.scrcpyforandroid.services.toClientOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

/** 单次 ADB 连接的超时（毫秒）。 */
private const val ADB_CONNECT_TIMEOUT_MS = 3_000L

/** 连接巡检的超时（毫秒）。 */
private const val ADB_KEEPALIVE_TIMEOUT_MS = 1_500L

/** 配对端口搜索的超时（毫秒）。 */
private const val PAIR_DISCOVER_TIMEOUT_MS = 12_000L

/**
 * Android 端投屏会话端口。
 *
 * 连接、配对与投屏会话经子模块的 [NativeAdbService] 与 [Scrcpy] 完成；页面只依赖端口契约。
 * 全屏控制页跳转由宿主的 [openFullscreen] 实现决定，本类只提供端口默认行为。
 *
 * 实例由应用级单例 [AndroidScrcpySessionHolder] 持有：旋转或重建主界面时，
 * 已建立的 adb 连接与正在运行的投屏会话不随组合销毁。
 *
 * @param context 应用上下文
 * @param openFullscreenAction 打开全屏控制页的动作
 */
class AndroidScrcpySessionPort(
    private val context: Context,
    private val openFullscreenAction: (ScrcpyEndpoint, String, ScrcpySettings) -> Unit,
) : ScrcpySessionPort {
    private var scrcpy: Scrcpy? = null

    /** 最近一次成功连接的端点；读取设备能力时复用。 */
    private var lastEndpoint: ScrcpyEndpoint? = null
    private val videoSizeListeners = mutableSetOf<(Int, Int) -> Unit>()
    private val listenersLock = Any()

    override suspend fun connect(endpoint: ScrcpyEndpoint): Boolean {
        val connected =
            withTimeoutOrNull(ADB_CONNECT_TIMEOUT_MS.milliseconds) {
                runCatching { NativeAdbService.connect(endpoint.host, endpoint.port) }.isSuccess
            } ?: false
        if (connected) lastEndpoint = endpoint
        return connected
    }

    override suspend fun disconnect() {
        runCatching { NativeAdbService.disconnect() }
    }

    override suspend fun isAdbConnected(): Boolean = NativeAdbService.isConnected()

    override suspend fun keepAlive(): Boolean =
        withTimeoutOrNull(ADB_KEEPALIVE_TIMEOUT_MS.milliseconds) {
            NativeAdbService.isConnected() && runCatching { NativeAdbService.shell("echo -n 1") }.isSuccess
        } ?: false

    override suspend fun discoverPairingPort(includeLanDevices: Boolean): ScrcpyEndpoint? =
        withContext(Dispatchers.IO) {
            NativeAdbService
                .discoverPairingService(timeoutMs = PAIR_DISCOVER_TIMEOUT_MS, includeLanDevices = includeLanDevices)
                ?.let { ScrcpyEndpoint(it.first, it.second) }
        }

    override suspend fun discoverConnectPort(includeLanDevices: Boolean): ScrcpyEndpoint? =
        withContext(Dispatchers.IO) {
            NativeAdbService
                .discoverConnectService(timeoutMs = PAIR_DISCOVER_TIMEOUT_MS, includeLanDevices = includeLanDevices)
                ?.let { ScrcpyEndpoint(it.first, it.second) }
        }

    override suspend fun pair(
        host: String,
        port: Int,
        code: String,
    ): Boolean = runCatching { NativeAdbService.pair(host, port, code) }.getOrDefault(false)

    /**
     * 当前已建立 adb 连接的设备列表。
     *
     * Android 端由投屏会话自身持有连接，未建立连接时为空。
     */
    override suspend fun connectedTargets(): List<ScrcpyConnectedTarget> {
        val endpoint = lastEndpoint ?: return emptyList()
        if (!isAdbConnected()) return emptyList()
        val label =
            withContext(Dispatchers.IO) {
                runCatching { fetchConnectedDeviceInfo(endpoint.host, endpoint.port) }.getOrNull()
            }?.model ?: endpoint.host
        return listOf(ScrcpyConnectedTarget(label = label, endpoint = endpoint))
    }

    override suspend fun deviceCapabilities(): ScrcpyDeviceCapabilities? {
        val endpoint = lastEndpoint ?: return null
        val info =
            withContext(Dispatchers.IO) {
                runCatching { fetchConnectedDeviceInfo(endpoint.host, endpoint.port) }.getOrNull()
            } ?: return null
        return ScrcpyDeviceCapabilities.of(model = info.model, sdkInt = info.sdkInt)
    }

    override fun startSession(settings: ScrcpySettings): Boolean {
        val instance =
            Scrcpy(
                appContext = context.applicationContext,
                customServerUri = settings.customServerUri,
                serverRemotePath = settings.serverRemotePath.ifBlank { ScrcpyDefaults.SERVER_REMOTE_PATH },
                lowLatency = settings.lowLatency,
            )
        scrcpy = instance
        return runCatching {
            runBlocking { instance.start(settings.toClientOptions()) }
            true
        }.onFailure { error -> Logger.e(TAG, "投屏启动失败", error) }.getOrDefault(false)
    }

    override fun stopSession() {
        val instance = scrcpy ?: return
        runCatching { runBlocking { instance.stop() } }
            .onFailure { error -> Logger.e(TAG, "投屏停止失败", error) }
        scrcpy = null
    }

    override fun isSessionRunning(): Boolean = scrcpy?.isStarted() == true

    override fun sessionSnapshot(): ScrcpySessionSnapshot? {
        val info = scrcpy?.getCurrentSession() ?: return null
        return ScrcpySessionSnapshot(
            deviceName = info.deviceName,
            width = info.width,
            height = info.height,
            codecLabel = info.codec?.string.orEmpty(),
        )
    }

    override fun addVideoSizeListener(listener: (Int, Int) -> Unit) {
        synchronized(listenersLock) { videoSizeListeners += listener }
        scrcpy?.let {
            // 画面尺寸变化经引擎回调，页面侧监听直接挂到引擎上
            NativeCoreFacade
                .addVideoSizeListener(listener)
        }
    }

    override fun removeVideoSizeListener(listener: (Int, Int) -> Unit) {
        synchronized(listenersLock) { videoSizeListeners -= listener }
        NativeCoreFacade
            .removeVideoSizeListener(listener)
    }

    override suspend fun listEncoders(): ScrcpyEncoderLists {
        val instance = scrcpy ?: error("投屏会话未启动")
        val (video, audio) = instance.listings.getEncoders(forceRefresh = true)
        return ScrcpyEncoderLists(
            videoEncoders = video.map { it.id },
            audioEncoders = audio.map { it.id },
            videoEncoderTypes = video.associate { it.id to it.type.s },
            audioEncoderTypes = audio.associate { it.id to it.type.s },
        )
    }

    override suspend fun listCameraSizes(): List<String> {
        val instance = scrcpy ?: error("投屏会话未启动")
        return instance.listings.getCameraSizes(forceRefresh = true)
    }

    /** Android 端有全屏投屏活动。 */
    override fun hasFullscreen(): Boolean = true

    override fun openFullscreen(
        endpoint: ScrcpyEndpoint,
        deviceName: String,
        settings: ScrcpySettings,
    ) = openFullscreenAction(endpoint, deviceName, settings)

    override fun createPinnedShortcut(
        endpoint: ScrcpyEndpoint,
        deviceName: String,
    ): Boolean =
        ScrcpyShortcuts.requestPin(
            context = context,
            deviceName = deviceName,
            deviceIp = endpoint.host,
            devicePort = endpoint.port,
        )

    private companion object {
        const val TAG = "AndroidScrcpySession"
    }
}

/**
 * 应用级投屏会话持有者。
 *
 * 会话对象与它的引擎实例跨 Activity 重建存活；页面只通过 [LocalScrcpySessionPort]
 * 取用同一实例，不再在组合内新建端口。
 */
object AndroidScrcpySessionHolder {
    private var port: AndroidScrcpySessionPort? = null

    /** 取得（必要时创建）应用级会话端口；全屏页跳转由宿主注入的上下文发起。 */
    fun get(context: Context): AndroidScrcpySessionPort {
        val appContext = context.applicationContext
        return port ?: synchronized(this) {
            port ?: AndroidScrcpySessionPort(appContext) { endpoint, deviceName, _ ->
                ScrcpyFullscreenActivity.start(
                    context = appContext,
                    ip = endpoint.host,
                    port = endpoint.port,
                    name = deviceName,
                    deviceUuid = GlobalSelectedDeviceHolder.selectedDevice?.uuid.orEmpty(),
                )
            }.also { port = it }
        }
    }
}

/** 读取应用级会话端口；仅供 Compose 页面使用。 */
@Composable
fun rememberAndroidScrcpySessionPort(context: Context): AndroidScrcpySessionPort = remember(context) { AndroidScrcpySessionHolder.get(context) }

/**
 * 为屏幕镜像页面提供安卓端设置与会话端口。
 *
 * 设置端口按页面记忆，会话端口取应用级单例：旋转或重建页面不销毁正在运行的投屏会话。
 *
 * @param content 需要读取上述端口的页面内容。
 */
@Composable
fun ProvideAndroidScrcpyPorts(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val settingsPort = remember { AndroidScrcpySettingsPort { it(null) } }
    val sessionPort = rememberAndroidScrcpySessionPort(context)
    CompositionLocalProvider(
        LocalScrcpySettingsPort provides settingsPort,
        LocalScrcpySessionPort provides sessionPort,
        content = content,
    )
}
