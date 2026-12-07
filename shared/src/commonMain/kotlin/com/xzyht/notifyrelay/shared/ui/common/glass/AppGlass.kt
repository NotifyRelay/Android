package com.xzyht.notifyrelay.shared.ui.common.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.xzyht.notifyrelay.shared.platform.port.system.GlassRenderPort
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop

/**
 * 玻璃界面统一入口。
 *
 * 参考 legado-with-MD3 与 KernelSU：开关状态全局分发，采样源由页面宿主创建并向下分发。
 * 公共门面读这两个 Local 决定切换普通形态还是 Glass 形态；关闭或缺少采样源时回落到普通
 * 组件或不透明的 glass fallback，不取景就不会触发同一次绘制既写图层又读图层的递归。
 */
object AppGlass {
    /** 玻璃开关是否开启；由两端根组合提供，随端口通知变化触发重组。 */
    val LocalEnabled = compositionLocalOf { false }

    /** 当前页面的采样源；由页面宿主提供，缺失时 Glass 组件走不透明 fallback。 */
    val LocalBackdrop = compositionLocalOf<LayerBackdrop?> { null }

    /** 当前玻璃外观配置；由两端根组合提供。 */
    val LocalAppearance = compositionLocalOf { GlassAppearance.DEFAULT }
}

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

/** 按开关创建采样源；关闭时返回 null，开启时记住一个随组合生命周期释放的 LayerBackdrop。 */
@Composable
fun rememberAppGlassBackdrop(enabled: Boolean): LayerBackdrop? = if (enabled) rememberLayerBackdrop() else null

/**
 * 页面玻璃宿主：按全局开关创建采样源并分发给子树。
 *
 * 调用方在 [content] 内读 [AppGlass.LocalBackdrop] 把源通过 layerBackdrop 挂到自己的内容容器，
 * 玻璃表面（顶栏、底栏、弹窗）作为兄弟节点读同一源取景，不对自身采样。
 */
@Composable
fun AppGlassHost(
    content: @Composable () -> Unit,
) {
    val backdrop = rememberAppGlassBackdrop(AppGlass.LocalEnabled.current)
    val appearance = rememberGlassAppearance()
    CompositionLocalProvider(
        AppGlass.LocalBackdrop provides backdrop,
        AppGlass.LocalAppearance provides appearance,
    ) {
        content()
    }
}
