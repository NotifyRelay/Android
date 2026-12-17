package com.xzyht.notifyrelay.shared.ui.pages.devicelist

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.shared.ui.common.glass.AppGlass
import com.xzyht.notifyrelay.shared.ui.common.glass.material
import com.xzyht.notifyrelay.shared.ui.common.glass.style
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils

/**
 * 收起态入口的设备名可用宽度上限，约四个汉字（body2 为 14sp）。
 *
 * 入口按钮按内容宽排版，过长会把按钮撑开、挤走相邻控件；超出此宽度后
 * 设备名在可用宽度内循环滚动。
 */
internal val DevicePanelEntryNameWidth = 56.dp

/** 收起态设备入口按钮的最大宽度；页签行保持可见，设备名在该宽度内滚动。 */
internal val DevicePanelEntryMaxWidth = 96.dp

/** 设备栏的宽度，常驻侧栏与弹出面板共用。取 280dp，是单窗格内容宽度的下限。 */
internal val DevicePanelBodyWidth = 280.dp

/** 侧面弹出面板的右侧圆角。 */
private val SidePanelCornerRadius = 24.dp

/**
 * 侧面弹出面板。
 *
 * 内容注册到 Scaffold 的 popup host，由宿主负责遮罩、返回键与层序：
 * 面板浮在页面内容之上，不再占用内容区宽度。面板自左边缘滑入，高度铺满，
 * 贴边一侧不出圆角，只有远离屏幕边缘的一侧带圆角。
 *
 * 宿主遮罩只做视觉变暗与拦截底层指针，不带点击回调：「点击面板外区域收起」
 * 由本组件铺满全屏的外层容器承担，面板自身吃掉落在其上的点击。
 *
 * 玻璃开关开启时面板表面取玻璃材质并读取页面采样源；关闭时用不透明背景。
 *
 * @param visible 显示状态；置为 false 即收起面板。
 * @param width 面板宽度。
 * @param onDismissRequest 请求关闭。
 * @param content 面板内容。
 */
@Composable
internal fun SidePanel(
    visible: MutableState<Boolean>,
    width: Dp,
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colorScheme = MiuixTheme.colorScheme
    val panelBackdrop = AppGlass.LocalBackdrop.current
    val enterTransition: EnterTransition =
        slideInHorizontally(
            initialOffsetX = { -it },
            animationSpec = spring(dampingRatio = 0.88f, stiffness = 450f),
        ) + fadeIn()
    val exitTransition: ExitTransition =
        slideOutHorizontally(
            targetOffsetX = { -it },
            animationSpec = spring(dampingRatio = 0.88f, stiffness = 450f),
        ) + fadeOut()
    MiuixPopupUtils.PopupLayout(
        visible = visible,
        enterTransition = enterTransition,
        exitTransition = exitTransition,
        enableWindowDim = true,
        enableBackHandler = true,
        // 不进根宿主：根 popup 层恒在根 dialog 层之上，面板若占根 popup 就会盖住
        // 设备列表页的配对码与删除确认弹窗，使它们弹不出来。留本页 Scaffold 的
        // popup 槽后，根 dialog 层覆盖到面板之上。
        renderInRootScaffold = false,
    ) {
        // 铺满全屏的内容层：接收面板外的点击并收起面板。
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissRequest,
                    ),
            contentAlignment = Alignment.TopStart,
        ) {
            val panelShape =
                GlassShape(
                    topStart = 0.dp,
                    topEnd = SidePanelCornerRadius,
                    bottomEnd = SidePanelCornerRadius,
                    bottomStart = 0.dp,
                )
            Box(
                modifier =
                    Modifier
                        .width(width)
                        .fillMaxHeight()
                        .clip(panelShape)
                        .then(
                            if (AppGlass.LocalEnabled.current) {
                                val appearance = AppGlass.LocalAppearance.current
                                Modifier.glassPanel(
                                    backdrop = panelBackdrop,
                                    shape = panelShape,
                                    style = appearance.style(isDark = colorScheme.background.luminance() < 0.5f),
                                    material = appearance.material(),
                                    shading = false,
                                    fallback = Modifier.background(colorScheme.background),
                                )
                            } else {
                                Modifier.background(colorScheme.background)
                            },
                        ),
            ) {
                // 面板自身吃掉点击，避免冒泡到外层触发收起。
                Box(modifier = Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})) {
                    CompositionLocalProvider(AppGlass.LocalRecordingBackdrops provides emptyList()) {
                        content()
                    }
                }
            }
        }
    }
}
