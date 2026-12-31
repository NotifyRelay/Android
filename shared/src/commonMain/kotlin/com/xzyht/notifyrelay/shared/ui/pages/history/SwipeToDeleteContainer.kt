package com.xzyht.notifyrelay.shared.ui.pages.history

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.symbol.VariableSymbol

/**
 * 侧滑动作容器：内容左滑露出末尾按钮，点击后回弹并回调动作。
 *
 * 侧滑手势与吸附由 Material3 的 [SwipeToDismissBox] 承担。通知历史、文件传输历史与超级岛历史共用本容器；
 * 动作默认是删除，取消传输等同类动作只换图标与配色。
 *
 * @param itemKey 条目键；键变化时重建侧滑状态，避免复用旧条目的偏移。
 * @param deleteWidthPx 动作区像素宽度。
 * @param deleteWidth 动作区宽度。
 * @param onDelete 点击动作按钮的回调。
 * @param icon 动作按钮图标。
 * @param actionLabel 动作按钮的无障碍描述。
 * @param actionColor 动作按钮底色。
 * @param content 条目内容。
 */
@Composable
fun SwipeToDeleteContainer(
    itemKey: Any,
    deleteWidthPx: Float,
    deleteWidth: Dp,
    onDelete: () -> Unit,
    icon: VariableSymbol,
    actionLabel: String,
    actionColor: Color,
    content: @Composable BoxScope.() -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    val revealWidth = with(LocalDensity.current) { deleteWidth.toPx() }.coerceAtMost(deleteWidthPx)
    key(itemKey) {
        val state =
            rememberSwipeToDismissBoxState(
                positionalThreshold = { totalDistance -> revealWidth.coerceAtMost(totalDistance) },
            )
        Box(modifier = Modifier.fillMaxWidth()) {
            SwipeToDismissBox(
                state = state,
                enableDismissFromStartToEnd = false,
                gesturesEnabled = true,
                backgroundContent = {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        if (state.targetValue == SwipeToDismissBoxValue.EndToStart) {
                            DeleteButton(
                                onClick = {
                                    coroutineScope.launch { state.reset() }
                                    onDelete()
                                },
                                modifier = Modifier.width(deleteWidth).fillMaxHeight(),
                                icon = icon,
                                contentDescription = actionLabel,
                                color = actionColor,
                            )
                        }
                    }
                },
            ) {
                Box(modifier = Modifier.fillMaxWidth(), content = content)
            }
        }
    }
}
