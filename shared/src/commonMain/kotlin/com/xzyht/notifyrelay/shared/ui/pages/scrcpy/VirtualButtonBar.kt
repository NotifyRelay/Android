package com.xzyht.notifyrelay.shared.ui.pages.scrcpy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.VirtualButtonAction
import com.xzyht.notifyrelay.shared.ui.common.glass.AppGlass
import com.xzyht.notifyrelay.shared.ui.common.preference.MiuixSpinnerItem
import com.xzyht.notifyrelay.shared.ui.common.preference.MiuixSpinnerOption
import com.xzyht.notifyrelay.shared.ui.common.runtime.rememberAppHaptics
import com.xzyht.notifyrelay.shared.ui.common.theme.UiSpacing
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.ListPopupDefaults
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.glass.GlassPopup
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.overlay.OverlayListPopup

/**
 * 投屏虚拟按钮条。
 *
 * 只有全屏形态：[outsideActions] 直接展示，[moreActions] 收进「更多」菜单。
 *
 * @param outsideActions 直接展示的按钮
 * @param moreActions 收进更多菜单的按钮
 */
class VirtualButtonBar(
    private val outsideActions: List<VirtualButtonAction>,
    private val moreActions: List<VirtualButtonAction>,
) {
    /** 半透明黑底、无圆角的按钮条。 */
    @Composable
    fun Fullscreen(
        onAction: (VirtualButtonAction) -> Unit,
        modifier: Modifier = Modifier,
    ) {
        val haptics = rememberAppHaptics()
        var showMorePopup by remember { mutableStateOf(false) }
        var moreAnchorBounds by remember { mutableStateOf(Rect.Zero) }

        Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(0.dp)) {
            outsideActions.forEach { action ->
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .onGloballyPositioned { coords ->
                                if (action == VirtualButtonAction.MORE) {
                                    moreAnchorBounds = coords.boundsInWindow()
                                }
                            },
                ) {
                    Button(
                        onClick = {
                            haptics.contextClick()
                            if (action == VirtualButtonAction.MORE) showMorePopup = true else onAction(action)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 0.dp,
                        minHeight = 16.dp,
                        insideMargin = PaddingValues(0.dp),
                        colors = ButtonDefaults.buttonColors(color = Color.Black.copy(alpha = 0.1f)),
                    ) {
                        Icon(virtualButtonIcon(action), contentDescription = action.title, tint = Color.White)
                    }
                    if (action == VirtualButtonAction.MORE) {
                        MorePopup(
                            show = showMorePopup,
                            moreActions = moreActions,
                            anchorBounds = moreAnchorBounds,
                            onDismiss = { showMorePopup = false },
                            onAction = {
                                onAction(it)
                                showMorePopup = false
                            },
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun BoxScope.MorePopup(
        show: Boolean,
        moreActions: List<VirtualButtonAction>,
        anchorBounds: Rect,
        onDismiss: () -> Unit,
        onAction: (VirtualButtonAction) -> Unit,
    ) {
        val haptics = rememberAppHaptics()
        val items =
            remember(moreActions) {
                moreActions.map { action ->
                    MiuixSpinnerOption(
                        icon = {
                            Icon(
                                virtualButtonIcon(action),
                                contentDescription = action.title,
                                modifier = Modifier.padding(end = UiSpacing.CardContent),
                            )
                        },
                        title = action.title,
                    )
                }
            }

        if (AppGlass.LocalEnabled.current) {
            GlassPopup(
                show = show,
                onDismissRequest = onDismiss,
                anchorBounds = anchorBounds,
                backdrop = AppGlass.LocalBackdrop.current,
            ) {
                moreActions.forEach { action ->
                    GlassPopupItem(
                        text = action.title,
                        icon = virtualButtonIcon(action),
                        onClick = {
                            haptics.confirm()
                            onAction(action)
                        },
                    )
                }
            }
        } else {
            OverlayListPopup(
                show = show,
                popupPositionProvider = ListPopupDefaults.ContextMenuPositionProvider,
                alignment = PopupPositionProvider.Align.TopEnd,
                onDismissRequest = onDismiss,
                renderInRootScaffold = true,
                enableWindowDim = false,
            ) {
                ListPopupColumn {
                    items.forEachIndexed { index, option ->
                        MiuixSpinnerItem(
                            option = option,
                            entryCount = items.size,
                            isSelected = false,
                            index = index,
                            onSelectedIndexChange = { selected ->
                                haptics.confirm()
                                onAction(moreActions[selected])
                            },
                        )
                    }
                }
            }
        }
    }
}
