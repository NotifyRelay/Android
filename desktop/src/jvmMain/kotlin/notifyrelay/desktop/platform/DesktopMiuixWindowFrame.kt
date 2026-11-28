package notifyrelay.desktop.platform

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.LocalMiuixWindowInfo
import top.yukonga.miuix.kmp.window.LocalWindowState
import top.yukonga.miuix.kmp.window.MiuixCaptionBar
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
 * 主窗口内容外壳：标题栏与内容区。
 *
 * 承载内容的 MiuixWindow 已在窗口顶部留出 captionBarHeight 高度的标题栏区，
 * 并自带最小化/最大化/关闭按钮。该区域的拖动命中由 WindowDraggableArea 提供：
 * 它按同样高度铺一条命中层，Windows 下命中即由系统按 HTCAPTION 平移窗口。
 * 内容区必须让出这条高度，否则会被标题栏盖住。
 *
 * @param state 窗口状态；最大化经 WindowState.placement 表达。
 * @param window 承载内容的 AWT 窗口，由调用方传入。
 * @param title 标题文本。
 * @param icon 标题栏图标；null 时不显示。
 * @param onMaximizedChanged 最大化状态变化回调。
 * @param onGeometrySettled 非最大化状态下窗口矩形稳定后的回调。
 * @param content 内容区。
 */
@Composable
internal fun DesktopMiuixWindowFrame(
    state: WindowState,
    window: ComposeWindow,
    title: String,
    icon: ImageBitmap?,
    onMaximizedChanged: (Boolean) -> Unit,
    onGeometrySettled: (Rectangle) -> Unit,
    content: @Composable () -> Unit,
) {
    WindowGeometrySaver(
        window = window,
        state = state,
        onMaximizedChanged = onMaximizedChanged,
        onGeometrySettled = onGeometrySettled,
    )

    val isFullscreen = LocalWindowState.current.placement == WindowPlacement.Fullscreen
    val captionBarHeight = LocalMiuixWindowInfo.current.captionBarHeight
    Column(Modifier.fillMaxSize()) {
        // 全屏时窗口不占标题栏高度，内容顶到屏幕边缘
        if (!isFullscreen && captionBarHeight > 0.dp) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(captionBarHeight)
                        .background(MiuixTheme.colorScheme.background),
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
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
    }
}

/**
 * 上报窗口几何变化。
 *
 * 移动与缩放都经延时合并：连续拖拽期间不落盘，停止 GEOMETRY_SAVE_DEBOUNCE_MS 后
 * 才在 Swing 事件线程回调一次 onGeometrySettled。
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
