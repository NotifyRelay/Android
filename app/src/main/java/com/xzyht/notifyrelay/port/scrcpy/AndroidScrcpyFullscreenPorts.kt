package com.xzyht.notifyrelay.port.scrcpy

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.data.config.ScrcpySettingsStore
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpyDefaults
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.ScrcpyDisplayPort
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.ScrcpyFullscreenSessionPort
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.ScrcpyFullscreenState
import io.github.miuzarte.scrcpyforandroid.nativecore.NativeAdbService
import io.github.miuzarte.scrcpyforandroid.scrcpy.Scrcpy
import io.github.miuzarte.scrcpyforandroid.services.fetchConnectedDeviceInfo
import io.github.miuzarte.scrcpyforandroid.services.toClientOptions
import io.github.miuzarte.scrcpyforandroid.widgets.FullscreenControlScreen
import io.github.miuzarte.scrcpyforandroid.widgets.ImeBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Android 端全屏投屏端口。
 *
 * 画面与触摸由子模块的 [FullscreenControlScreen] 提供，会话与输入注入由子模块的 [Scrcpy] 提供；
 * 本类只把它们包成 [ScrcpyDisplayPort] 与 [ScrcpyFullscreenSessionPort]。
 *
 * @param context 应用上下文
 * @param deviceIp 设备地址
 * @param devicePort adb 端口
 * @param deviceName 设备显示名
 */
class AndroidScrcpyFullscreenPorts(
    private val context: Context,
    private val deviceIp: String,
    private val devicePort: Int,
    private val deviceName: String,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val workScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inputScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var scrcpy: Scrcpy? = null
    private var sessionInfo by mutableStateOf<Scrcpy.Session.SessionInfo?>(null)
    private var state by mutableStateOf<ScrcpyFullscreenState>(ScrcpyFullscreenState.Connecting)
    private var fps by mutableFloatStateOf(0f)

    /** 画面与触摸槽位。 */
    val displayPort: ScrcpyDisplayPort =
        object : ScrcpyDisplayPort {
            @Composable
            override fun Display(
                deviceWidth: Int,
                deviceHeight: Int,
                imeToken: Int,
                onTouch: (Int, Long, Int, Int, Float, Int) -> Unit,
                onCommitText: (String) -> Unit,
                onDeleteSurrounding: (Int, Int) -> Unit,
                modifier: Modifier,
            ) {
                val session = sessionInfo ?: return
                val scope = rememberCoroutineScope()
                FullscreenControlScreen(
                    session = session,
                    scrcpySession = null,
                    onDismiss = {},
                    enableBackHandler = false,
                    onInjectTouch = { action, pointerId, x, y, pressure, buttons ->
                        onTouch(action, pointerId, x, y, pressure, buttons)
                    },
                    ime =
                        ImeBridge(
                            requestToken = imeToken,
                            onCommitText = { text -> onCommitText(text) },
                            onDeleteSurrounding = { before, after -> onDeleteSurrounding(before, after) },
                            onKeyEvent = { event ->
                                scope.launch { forwardKey(event) }
                                true
                            },
                        ),
                )
            }
        }

    /** 会话控制槽位。 */
    val sessionPort: ScrcpyFullscreenSessionPort =
        object : ScrcpyFullscreenSessionPort {
            override fun state(): ScrcpyFullscreenState = this@AndroidScrcpyFullscreenPorts.state

            override fun start() = startSession()

            override fun stop() {
                workScope.launch {
                    runCatching { scrcpy?.stop() }
                    runCatching { NativeAdbService.disconnect() }
                    mainHandler.post { state = ScrcpyFullscreenState.Failed("已退出") }
                }
            }

            override fun currentFps(): Float = fps

            override fun injectTouch(
                action: Int,
                pointerId: Long,
                x: Int,
                y: Int,
                pressure: Float,
                buttons: Int,
            ) {
                val current = sessionInfo ?: return
                val instance = scrcpy ?: return
                inputScope.launch {
                    runCatching {
                        instance.injectTouch(
                            action = action,
                            pointerId = pointerId,
                            x = x,
                            y = y,
                            screenWidth = current.width,
                            screenHeight = current.height,
                            pressure = pressure,
                            actionButton = 0,
                            buttons = buttons,
                        )
                    }
                }
            }

            override fun injectKeycode(
                action: Int,
                keycode: Int,
            ) {
                val instance = scrcpy ?: return
                inputScope.launch { runCatching { instance.injectKeycode(action, keycode) } }
            }

            override suspend fun commitText(text: String) {
                val instance = scrcpy ?: return
                val useClipboard = text.any { it.code > 0x7F }
                withContext(Dispatchers.IO) {
                    runCatching {
                        if (useClipboard) instance.setClipboard(text, paste = true) else instance.injectText(text)
                    }
                }
            }

            override suspend fun deleteSurroundingText(
                beforeLength: Int,
                afterLength: Int,
            ) {
                val instance = scrcpy ?: return
                withContext(Dispatchers.IO) {
                    runCatching {
                        repeat(beforeLength.coerceAtLeast(0)) {
                            instance.injectKeycode(0, KeyEvent.KEYCODE_DEL)
                            instance.injectKeycode(1, KeyEvent.KEYCODE_DEL)
                        }
                        repeat(afterLength.coerceAtLeast(0)) {
                            instance.injectKeycode(0, KeyEvent.KEYCODE_FORWARD_DEL)
                            instance.injectKeycode(1, KeyEvent.KEYCODE_FORWARD_DEL)
                        }
                    }
                }
            }
        }

    private suspend fun forwardKey(event: KeyEvent) {
        val instance = scrcpy ?: return
        withContext(Dispatchers.IO) {
            runCatching {
                instance.injectKeycode(
                    action = event.action,
                    keycode = event.keyCode,
                    repeat = event.repeatCount,
                    metaState = event.metaState,
                )
            }
        }
    }

    /** 启动会话：连接 adb、读取设备信息并启动投屏。 */
    private fun startSession() {
        workScope.launch {
            mainHandler.post { state = ScrcpyFullscreenState.Connecting }
            val connected =
                runCatching { NativeAdbService.connect(deviceIp, devicePort) }
                    .onFailure { error -> Logger.e(TAG, "ADB 连接失败", error) }
                    .isSuccess
            if (!connected) {
                mainHandler.post { state = ScrcpyFullscreenState.Failed("ADB 连接失败") }
                return@launch
            }

            val info = runCatching { fetchConnectedDeviceInfo(deviceIp, devicePort) }.getOrNull()
            mainHandler.post { state = ScrcpyFullscreenState.Starting }

            val settings = ScrcpySettingsStore.load(null)
            val instance =
                Scrcpy(
                    appContext = context.applicationContext,
                    customServerUri = settings.customServerUri,
                    serverRemotePath = settings.serverRemotePath.ifBlank { ScrcpyDefaults.SERVER_REMOTE_PATH },
                    lowLatency = settings.lowLatency,
                )
            scrcpy = instance

            val session =
                runCatching { instance.start(settings.toClientOptions()) }
                    .onFailure { error ->
                        Logger.e(TAG, "投屏启动失败", error)
                        mainHandler.post {
                            state = ScrcpyFullscreenState.Failed("投屏启动失败：" + (error.message ?: ""))
                        }
                    }.getOrNull() ?: return@launch

            sessionInfo = session
            mainHandler.post {
                state =
                    ScrcpyFullscreenState.Running(
                        deviceName = info?.model ?: deviceName,
                        width = session.width,
                        height = session.height,
                        codecLabel = session.codec?.string.orEmpty(),
                    )
            }
        }
    }

    private companion object {
        const val TAG = "AndroidScrcpyFullscreen"
    }
}
