package com.xzyht.notifyrelay.shared.ui.common.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.xzyht.notifyrelay.shared.platform.port.system.GlassRenderPort
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop

/**
 * 玻璃界面统一入口。
 *
 * 参考 legado-with-MD3 的 `AppScaffold`：开关状态全局分发，采样源由页面外壳创建并向下分发，
 * 玻璃表面作为采样录制层的兄弟节点取景。常态下各玻璃表面均按所属采样源取景；只有表面位于
 * 自己将要读取的那个录制层内部（自采样）时，[samplingBackdrop] 返回 null，表面走不采样回退。
 */
object AppGlass {
    /** 玻璃开关是否开启；由两端根组合提供，随端口通知变化触发重组。 */
    val LocalEnabled = compositionLocalOf { false }

    /** 当前页面的采样源；由页面外壳提供。为 null 时玻璃表面走不透明 fallback。 */
    val LocalBackdrop = compositionLocalOf<LayerBackdrop?> { null }

    /** 当前玻璃外观配置；由两端根组合提供。 */
    val LocalAppearance = compositionLocalOf { GlassAppearance.DEFAULT }

    /** 当前组合所在的各录制层所用采样源（由外到内）；由 [AppGlassSource] 维护。 */
    val LocalRecordingBackdrops = compositionLocalOf<List<Backdrop>> { emptyList() }

    /** 当前玻璃表面实际取景的采样源；自采样时返回 null。 */
    @Composable
    fun samplingBackdrop(): LayerBackdrop? = samplingBackdropOf(LocalBackdrop.current, LocalRecordingBackdrops.current)

    /** 显式传入的采样源在当前录制上下文中实际取景的源；请求的源正在录制时返回 null。 */
    @Composable
    fun resolveBackdrop(requested: Backdrop?): Backdrop? = samplingBackdropOf(requested, LocalRecordingBackdrops.current)
}

/** 玻璃表面实际取景的源：请求的源出现在录制栈中时返回 null，否则原样返回。 */
internal fun <T : Backdrop> samplingBackdropOf(
    requested: T?,
    recording: List<Backdrop>,
): T? = requested?.takeUnless { recording.any { layer -> layer === it } }

/**
 * 读取玻璃开关，并在端口通知变化时更新状态。
 *
 * [GlassRenderPort.setEnabled] 只通知监听者，不触发组合重组；
 * 这里注册监听并写入 state，让开关翻转后整棵界面树拿到新值。
 */
@Composable
fun rememberAppGlassEnabled(port: GlassRenderPort): Boolean {
    var enabled by remember { mutableStateOf(port.enabled()) }
    DisposableEffect(port) {
        val listener = { enabled = port.enabled() }
        port.addListener(listener)
        onDispose { port.removeListener(listener) }
    }
    return enabled
}

/**
 * 按开关创建采样源；关闭时返回 null，开启时记住一个随组合生命周期释放的 LayerBackdrop。
 *
 * 每个页面外壳各自建立一份：内层外壳的录制层可以落在外层录制层内，两层互不相同，任何一次绘制
 * 都只读别人写的图层。
 *
 * @param enabled 玻璃开关是否开启。
 * @param backgroundColor 录制层底色；取页面背景色，使采样区域始终不透明。
 */
@Composable
fun rememberAppGlassBackdrop(
    enabled: Boolean,
    backgroundColor: Color = Color.Unspecified,
): LayerBackdrop? = if (enabled) rememberLayerBackdrop(backgroundColor = backgroundColor) else null

/**
 * 页面玻璃宿主：按全局开关创建本页采样源并分发给子树。
 *
 * 本组件只创建并分发，不录制内容；调用方在正文容器外再包一层 [AppGlassSource] 完成录制，
 * 并把顶栏、底栏、页签栏、悬浮工具栏与弹窗画在录制层之外。
 *
 * @param backgroundColor 录制层底色；取页面背景色。
 * @param content 页面内容。
 */
@Composable
fun AppGlassHost(
    backgroundColor: Color = Color.Unspecified,
    content: @Composable () -> Unit,
) {
    val backdrop = rememberAppGlassBackdrop(AppGlass.LocalEnabled.current, backgroundColor)
    val appearance = rememberGlassAppearance()
    CompositionLocalProvider(
        AppGlass.LocalBackdrop provides backdrop,
        AppGlass.LocalAppearance provides appearance,
    ) {
        content()
    }
}

/**
 * 把 [content] 录进当前页面的采样源，供玻璃表面取景。
 *
 * 玻璃表面应写在 [content] 之外：录制层在里面读自己时会让同一次绘制既写图层又读图层，
 * 桌面端栈溢出退出、Android 端 RenderThread 收到 SIGSEGV。落在录制层内且读取该源的表面由
 * [AppGlass.resolveBackdrop] 降级为不采样；没有采样源时只转发内容。
 *
 * @param modifier 应用于录制容器的修饰符。
 * @param content 要录制的内容。
 */
@Composable
fun AppGlassSource(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val backdrop = AppGlass.LocalBackdrop.current
    if (backdrop == null) {
        Box(modifier = modifier, content = { content() })
        return
    }
    val recording = AppGlass.LocalRecordingBackdrops.current
    CompositionLocalProvider(AppGlass.LocalRecordingBackdrops provides (recording + backdrop)) {
        Box(modifier = modifier.layerBackdrop(backdrop), content = { content() })
    }
}
