package com.xzyht.notifyrelay.shared.ui.common.preference

import androidx.compose.runtime.Composable
import com.xzyht.notifyrelay.shared.platform.port.system.LocalGlassRenderPort
import top.yukonga.miuix.kmp.layout.DialogMotion
import top.yukonga.miuix.kmp.layout.SheetMotion

/**
 * 当前生效的弹窗动效。
 *
 * 玻璃渲染开启时用 [DialogMotion.Glass]（HyperOS 桌面玻璃弹窗），否则用
 * [DialogMotion.Default]（HyperOS 系统弹窗）。
 */
@Composable
fun appDialogMotion(): DialogMotion = if (LocalGlassRenderPort.current.enabled()) DialogMotion.Glass else DialogMotion.Default

/**
 * 当前生效的底部抽屉动效。
 *
 * 玻璃渲染开启时用 [SheetMotion.Glass]，否则用 [SheetMotion.Default]。
 */
@Composable
fun appSheetMotion(): SheetMotion = if (LocalGlassRenderPort.current.enabled()) SheetMotion.Glass else SheetMotion.Default
