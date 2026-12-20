package com.xzyht.notifyrelay.shared.ui.pages.scrcpy

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpySettings
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.VirtualButtonAction
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.VirtualButtonLayout
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.LocalScrcpyDisplayPort
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.LocalScrcpyFullscreenSessionPort
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.ScrcpyFullscreenState
import com.xzyht.notifyrelay.shared.ui.common.theme.UiSpacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

/**
 * 全屏投屏页。
 *
 * 只负责界面：画面与触摸由 [LocalScrcpyDisplayPort] 提供，会话控制与输入注入由
 * [LocalScrcpyFullscreenSessionPort] 提供。窗口、返回手势与画中画由宿主 Activity 处理。
 *
 * @param settings 启动配置
 * @param onExit 退出全屏
 */
@Composable
fun ScrcpyFullscreenPage(
    settings: ScrcpySettings,
    onExit: () -> Unit,
) {
    val display = LocalScrcpyDisplayPort.current ?: error("LocalScrcpyDisplayPort 未提供")
    val session = LocalScrcpyFullscreenSessionPort.current ?: error("LocalScrcpyFullscreenSessionPort 未提供")
    val scope = rememberCoroutineScope()

    val stateHolder = remember { mutableStateOf<ScrcpyFullscreenState>(ScrcpyFullscreenState.Connecting) }
    val state: ScrcpyFullscreenState = stateHolder.value
    val fpsHolder = remember { mutableStateOf(0f) }
    val imeHolder = remember { mutableIntStateOf(0) }
    val buttonsHolder = remember { mutableStateOf(settings.showFullscreenVirtualButtons) }

    val layout = remember(settings.virtualButtonsLayout) { VirtualButtonLayout.parse(settings.virtualButtonsLayout) }
    val (outside, more) = remember(layout) { VirtualButtonLayout.split(layout) }
    val bar = remember(outside, more) { VirtualButtonBar(outside, more) }

    LaunchedEffect(Unit) {
        session.start()
        stateHolder.value = session.state()
    }

    LaunchedEffect(state) {
        if (state !is ScrcpyFullscreenState.Running) return@LaunchedEffect
        while (true) {
            fpsHolder.value = session.currentFps()
            delay(500L.milliseconds)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        when (val current = state) {
            is ScrcpyFullscreenState.Connecting -> CenterHint("正在连接设备…")

            is ScrcpyFullscreenState.Starting -> CenterHint("正在启动投屏…")

            is ScrcpyFullscreenState.Failed -> CenterHint(current.message)

            is ScrcpyFullscreenState.Running -> {
                display.Display(
                    deviceWidth = current.width,
                    deviceHeight = current.height,
                    imeToken = imeHolder.intValue,
                    onTouch = { action, pointerId, x, y, pressure, buttons ->
                        session.injectTouch(action, pointerId, x, y, pressure, buttons)
                    },
                    onCommitText = { text -> scope.launch { session.commitText(text) } },
                    onDeleteSurrounding = { before, after ->
                        scope.launch { session.deleteSurroundingText(before, after) }
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                if (settings.fullscreenDebugInfoEnabled) {
                    DebugOverlay(
                        width = current.width,
                        height = current.height,
                        fps = fpsHolder.value,
                        deviceName = current.deviceName,
                    )
                }

                Column(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                    if (buttonsHolder.value) {
                        bar.Fullscreen(
                            onAction = { action ->
                                when (action) {
                                    VirtualButtonAction.MORE, VirtualButtonAction.PIP -> Unit
                                    VirtualButtonAction.IME -> imeHolder.intValue = if (imeHolder.intValue == 0) 1 else 0
                                    else ->
                                        action.keycode?.let { keycode ->
                                            session.injectKeycode(0, keycode)
                                            session.injectKeycode(1, keycode)
                                        }
                                }
                            },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(UiSpacing.CardContent),
                        horizontalArrangement = Arrangement.spacedBy(UiSpacing.Medium),
                    ) {
                        TextButton(text = "退出", onClick = onExit, modifier = Modifier.weight(1f))
                        TextButton(
                            text = if (buttonsHolder.value) "隐藏按钮" else "显示按钮",
                            onClick = { buttonsHolder.value = !buttonsHolder.value },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

/** 居中的单行提示。 */
@Composable
private fun CenterHint(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text = text, color = Color.White, fontSize = 15.sp)
    }
}

/** 调试浮层：分辨率、帧率与设备名。 */
@Composable
private fun DebugOverlay(
    width: Int,
    height: Int,
    fps: Float,
    deviceName: String,
) {
    Box(
        modifier =
            Modifier
                .padding(start = UiSpacing.CardContent, top = UiSpacing.CardContent)
                .background(Color.Black.copy(alpha = 0.5f))
                .padding(horizontal = UiSpacing.CardContent, vertical = UiSpacing.Medium),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(UiSpacing.Tiny)) {
            Text(
                text = deviceName + " · " + width + "x" + height,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(text = "FPS: " + (fps * 10f).roundToInt() / 10f, color = Color.White, fontSize = 13.sp)
        }
    }
}
