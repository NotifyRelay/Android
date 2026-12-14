package com.xzyht.notifyrelay.shared.ui.pages.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.shared.ui.common.glass.AppGlass
import com.xzyht.notifyrelay.shared.ui.common.glass.AppGlassSource
import com.xzyht.notifyrelay.shared.ui.common.glass.AppGlassTopFade
import com.xzyht.notifyrelay.shared.ui.common.glass.AppGlassTopFadeHeight
import com.xzyht.notifyrelay.shared.ui.common.glass.material
import com.xzyht.notifyrelay.shared.ui.common.glass.rememberAppGlassBackdrop
import com.xzyht.notifyrelay.shared.ui.common.glass.rememberGlassAppearance
import com.xzyht.notifyrelay.shared.ui.common.glass.style
import com.xzyht.notifyrelay.shared.ui.common.glass.surfaceAlphaMultiplier
import com.xzyht.notifyrelay.shared.ui.common.layout.LocalScrollableTopAppBarInset
import com.xzyht.notifyrelay.shared.ui.common.preference.DoubleClickConfirmButton
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.BottomBarClearance
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.FloatingToolbar
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ToolbarPosition
import top.yukonga.miuix.kmp.glass.GlassFloatingToolbar
import top.yukonga.miuix.kmp.theme.Colors

/**
 * 历史类页面的统一外壳：内容区 + 右下角「清除」悬浮按钮。
 *
 * 通知、超级岛与文件传输三个历史页共用同一套外壳与清除交互，
 * 差异只在 [showClearAction] 的显示条件与内容本身。
 *
 * 玻璃开关打开时本页自建采样源：内容容器录制，悬浮工具栏作为其兄弟节点取景；
 * 采样源同时下发给本页子树，页内弹窗读同一源。
 *
 * 页面若还有需要常驻在列表上方的操作（开关、目录入口等），经 [toolbarActions] 放进同一个悬浮工具栏，
 * 与清除按钮并排；它们不再占列表上方的固定位置，列表因此能从页面顶端开始滚动。
 *
 * @param showClearAction 是否显示清除按钮；列表为空时为 false。
 * @param onClear 确认清除后的回调。
 * @param colorScheme 当前配色。
 * @param contentPadding 内容区内边距。
 * @param toolbarActions 与清除按钮并排的页面操作；为 null 时工具栏只有清除按钮。
 * @param content 页面内容。
 */
@Composable
fun HistoryClearScaffold(
    showClearAction: Boolean,
    onClear: () -> Unit,
    colorScheme: Colors,
    contentPadding: Dp = 16.dp,
    toolbarActions: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val enabled = AppGlass.LocalEnabled.current
    val pageBackdrop = rememberAppGlassBackdrop(enabled, backgroundColor = colorScheme.background)
    val appearance = rememberGlassAppearance()
    val clearButton: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            toolbarActions?.invoke()
            DoubleClickConfirmButton(
                text = "清除",
                confirmText = "确认?",
                onClick = {},
                onConfirm = onClear,
                colors = ButtonDefaults.buttonColorsPrimary(),
                confirmColors = ButtonDefaults.buttonColors(color = colorScheme.error),
                textColor = colorScheme.onPrimary,
                confirmTextColor = colorScheme.onError,
            )
        }
    }
    Scaffold(
        containerColor = colorScheme.background,
        floatingToolbar = {
            // 工具栏只要还有内容就挂着：清除按钮按条件出现，页面的操作恒定。
            if (showClearAction || toolbarActions != null) {
                // 主界面底栏悬浮在页面之上；只把悬浮按钮抬到它上方，内容仍可延伸进去
                Box(modifier = Modifier.padding(bottom = BottomBarClearance)) {
                    if (enabled) {
                        GlassFloatingToolbar(
                            backdrop = pageBackdrop,
                            cornerRadius = 20.dp,
                            style = appearance.style(colorScheme.background.luminance() < 0.5f),
                            material = appearance.material(),
                            surfaceAlpha = appearance.surfaceAlphaMultiplier,
                        ) {
                            clearButton()
                        }
                    } else {
                        FloatingToolbar(
                            color = colorScheme.primary,
                            cornerRadius = 20.dp,
                            showDivider = false,
                        ) {
                            clearButton()
                        }
                    }
                }
            }
        },
        floatingToolbarPosition = ToolbarPosition.BottomEnd,
        content = { paddingValues ->
            CompositionLocalProvider(
                AppGlass.LocalBackdrop provides pageBackdrop,
                // 本页没有顶栏，滚动容器要把过渡带的高度让出来，条目才会从带下面穿出来。
                LocalScrollableTopAppBarInset provides AppGlassTopFadeHeight,
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
                    // 录制层：只有正文进采样源，顶部过渡带是它的兄弟节点。
                    AppGlassSource(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .padding(contentPadding),
                            content = content,
                        )
                    }
                    // 页面没有顶栏：列表滚到顶端时用这条带做模糊过渡，代替顶栏的取景。
                    AppGlassTopFade(modifier = Modifier.align(Alignment.TopCenter))
                }
            }
        },
    )
}
