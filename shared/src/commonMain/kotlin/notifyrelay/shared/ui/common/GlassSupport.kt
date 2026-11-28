package notifyrelay.shared.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import notifyrelay.shared.ui.port.LocalGlassRenderPort
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop

/**
 * 当前页面的玻璃采样源。
 *
 * 玻璃组件（GlassDialog / GlassNavigationBar / GlassBottomSheet）从该处取 Backdrop 采样
 * 其背后的页面内容。玻璃渲染关闭时为 null，组件回落到不透明填充。
 */
val LocalGlassBackdrop =
    staticCompositionLocalOf<Backdrop?> { null }

/**
 * 玻璃采样宿主：开启玻璃渲染时为主机内容建立录制层并向下提供 [LocalGlassBackdrop]。
 *
 * 录制层只覆盖 [content]；弹窗与底栏作为兄弟节点绘制在它之外，因此不会采样到自身。
 * 关闭玻璃渲染时直接透传 [content]，不建立任何额外图层。
 *
 * @param content 被采样的主机内容（页面与导航容器）。
 */
@Composable
fun GlassBackdropHost(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (!LocalGlassRenderPort.current.enabled()) {
        content()
        return
    }
    val backdrop = rememberLayerBackdrop()
    CompositionLocalProvider(LocalGlassBackdrop provides backdrop) {
        Box(modifier = modifier.fillMaxSize().layerBackdrop(backdrop)) {
            content()
        }
    }
}
