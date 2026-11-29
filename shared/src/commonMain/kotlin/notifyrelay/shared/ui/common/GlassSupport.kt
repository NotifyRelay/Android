package notifyrelay.shared.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import notifyrelay.shared.ui.port.LocalGlassRenderPort
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape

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
    val glassPort = LocalGlassRenderPort.current
    // 订阅开关：值变化时重建录制层，页面随即在玻璃与非玻璃形态间切换
    var enabled by remember { mutableStateOf(glassPort.enabled()) }
    DisposableEffect(glassPort) {
        val listener = { enabled = glassPort.enabled() }
        glassPort.addListener(listener)
        onDispose { glassPort.removeListener(listener) }
    }
    if (!enabled) {
        Box(modifier = modifier.fillMaxSize()) {
            content()
        }
        return
    }
    val backdrop = rememberLayerBackdrop()
    CompositionLocalProvider(LocalGlassBackdrop provides backdrop) {
        Box(modifier = modifier.fillMaxSize().layerBackdrop(backdrop)) {
            content()
        }
    }
}

/** 页面内嵌玻璃表面的投影档位：卡片与按钮随内容浮起，输入框不投影。 */
enum class GlassSurfaceShadow {
    /** 不投影。 */
    None,

    /** 常规投影。 */
    Regular,
}

/**
 * 页面内嵌元素的玻璃表面。
 *
 * 卡片、输入框与按钮共用这一处构造：取宿主下发的采样源为该表面做模糊，再叠材质颜色层、
 * 受光边缘与投影。折射一律关闭——这些组件在一页里成组出现，每个实例都是一次独立的背景采样，
 * 开启折射会让着色器开销随实例数线性上升。
 *
 * 修饰符按参数记忆，重组不重建模糊管线。
 *
 * @param backdrop 宿主下发的页面采样源。
 * @param shape 表面轮廓，与裁剪、描边共用。
 * @param material 模糊半径与颜色层。
 * @param isDark 是否深色主题，决定描边与投影的明暗。
 * @param shadow 投影档位。
 */
@Composable
fun rememberGlassSurface(
    backdrop: Backdrop,
    shape: GlassShape,
    material: GlassMaterial,
    isDark: Boolean,
    shadow: GlassSurfaceShadow = GlassSurfaceShadow.Regular,
): Modifier =
    remember(backdrop, shape, material, isDark, shadow) {
        Modifier.glassPanel(
            backdrop = backdrop,
            shape = shape,
            material = material,
            stroke = GlassEdgeStrokes.forTheme(isDark, GlassEdgeStrokes.SmallLight, GlassEdgeStrokes.SmallDark),
            shadow = if (shadow == GlassSurfaceShadow.Regular) GlassShadows.Regular else null,
            shading = false,
        )
    }
