package notifyrelay.desktop.platform

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import notifyrelay.shared.ui.common.NotifyRelayTheme
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.LocalMiuixWindowInfo
import top.yukonga.miuix.kmp.window.MiuixCaptionBar
import top.yukonga.miuix.kmp.window.MiuixWindow
import top.yukonga.miuix.kmp.window.MiuixWindowProperties
import top.yukonga.miuix.kmp.window.WindowDraggableArea
import java.awt.Rectangle
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.util.Timer
import java.util.TimerTask
import javax.swing.SwingUtilities

/** 移动/缩放停止到落盘之间的等待时长，期间再次变化则重新计时。 */
private const val GEOMETRY_SAVE_DEBOUNCE_MS = 500L

/** 标题栏图标边长。 */
private val TITLE_ICON_SIZE = 18.dp

/**
 * 主窗口。
 *
 * 标题栏、最小化/最大化/关闭按钮、窗口圆角与四边四角缩放由 miuix-window 提供；
 * 本函数负责主题作用域、标题栏内容与几何落盘。
 *
 * 主题在窗口外层提供：窗口背景、标题栏文字与内容读同一份 MiuixTheme，
 * 放进窗口内容里时窗口层这两处会取到默认浅色主题。
 *
 * 标题栏按钮与原生背板的明暗取应用主题而非系统主题：应用主题与系统主题相反时，跟随系统会让按钮图标与标题栏同色。
 *
 * 最小尺寸取 [DesktopWindowPlacement] 的常量，与还原时的裁剪同源：miuix-window 把 minSize 的 dp 数值按像素设给窗口，故此处传像素值对应的 dp。
 *
 * 内容区让出 captionBarHeight：MiuixWindow 在该高度内铺标题栏，本函数在其上放拖动命中层与标题。
 * 全屏时该高度为 0，标题栏不绘制、内容顶到屏幕边缘。每个窗口只允许一个 WindowDraggableArea。
 *
 * @param darkTheme 应用当前是否为深色主题。
 * @param state 窗口状态；最大化与全屏经 WindowState.placement 表达。
 * @param onCloseRequest 关闭回调；由 [DesktopWindowController] 隐藏到托盘。
 * @param title 标题文本。
 * @param icon 标题栏图标；null 时不显示。
 * @param onMaximizedChanged 最大化状态变化回调。
 * @param onGeometrySettled 非最大化状态下窗口矩形稳定后的回调。
 * @param content 窗口内容。
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun DesktopMainWindow(
    darkTheme: Boolean,
    state: WindowState,
    onCloseRequest: () -> Unit,
    title: String,
    icon: ImageBitmap?,
    onMaximizedChanged: (Boolean) -> Unit,
    onGeometrySettled: (Rectangle) -> Unit,
    content: @Composable FrameWindowScope.() -> Unit,
) {
    val properties =
        MiuixWindowProperties.default(
            minSize = DpSize(DesktopWindowPlacement.MIN_WIDTH_DP, DesktopWindowPlacement.MIN_HEIGHT_DP),
            captionButtonIsDarkTheme = darkTheme,
            backgroundIsDarkTheme = darkTheme,
        )
    NotifyRelayTheme(darkTheme = darkTheme) {
        MiuixWindow(
            onCloseRequest = onCloseRequest,
            state = state,
            title = title,
            properties = properties,
        ) {
            WindowGeometrySaver(
                window = window,
                state = state,
                onMaximizedChanged = onMaximizedChanged,
                onGeometrySettled = onGeometrySettled,
            )
            Column(Modifier.fillMaxSize()) {
                DesktopCaptionBar(title = title, icon = icon)
                Box(Modifier.weight(1f).fillMaxWidth()) { content() }
            }
        }
    }
}

/**
 * 标题栏内容：拖动命中层与标题文字。
 *
 * 全屏时 MiuixWindow 上报的标题栏高度为 0，此处不绘制任何内容。
 *
 * @param title 标题文本。
 * @param icon 标题图标；null 时不显示。
 */
@Composable
private fun ColumnScope.DesktopCaptionBar(
    title: String,
    icon: ImageBitmap?,
) {
    val captionBarHeight = LocalMiuixWindowInfo.current.captionBarHeight
    if (captionBarHeight <= 0.dp) return
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(captionBarHeight)
                .background(MiuixTheme.colorScheme.surface),
    ) {
        // 每个窗口只允许一个 WindowDraggableArea，重复注册会抛 IllegalStateException
        WindowDraggableArea()
        MiuixCaptionBar {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.width(8.dp))
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = null,
                        modifier = Modifier.size(TITLE_ICON_SIZE),
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = title,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onBackground,
                )
            }
        }
    }
}

/**
 * 上报窗口几何变化。
 *
 * 移动与缩放都经延时合并：连续拖拽期间不落盘，停止 [GEOMETRY_SAVE_DEBOUNCE_MS] 后
 * 才在 Swing 事件线程回调一次 [onGeometrySettled]。
 *
 * @param window 被监听的窗口。
 * @param state 用来判定当前是否最大化。
 * @param onMaximizedChanged 最大化状态变化回调。
 * @param onGeometrySettled 非最大化状态下窗口矩形稳定后的回调。
 */
@Composable
private fun WindowGeometrySaver(
    window: ComposeWindow,
    state: WindowState,
    onMaximizedChanged: (Boolean) -> Unit,
    onGeometrySettled: (Rectangle) -> Unit,
) {
    val maximized = state.placement == WindowPlacement.Maximized
    DisposableEffect(window, maximized) {
        onMaximizedChanged(maximized)
        onDispose { }
    }

    DisposableEffect(window) {
        val pending = arrayOfNulls<Timer>(1)
        val listener =
            object : ComponentAdapter() {
                override fun componentMoved(event: ComponentEvent) = schedule()

                override fun componentResized(event: ComponentEvent) = schedule()

                private fun schedule() {
                    pending[0]?.cancel()
                    pending[0] =
                        Timer("window-geometry-save", true).apply {
                            schedule(
                                object : TimerTask() {
                                    override fun run() {
                                        SwingUtilities.invokeLater {
                                            if (state.placement != WindowPlacement.Maximized) {
                                                onGeometrySettled(
                                                    Rectangle(window.x, window.y, window.width, window.height),
                                                )
                                            }
                                        }
                                    }
                                },
                                GEOMETRY_SAVE_DEBOUNCE_MS,
                            )
                        }
                }
            }
        window.addComponentListener(listener)
        onDispose {
            window.removeComponentListener(listener)
            pending[0]?.cancel()
        }
    }
}
