package notifyrelay.shared.ui.pages.history

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.snapTo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.launch
import notifyrelay.shared.ui.pages.DeleteButton
import notifyrelay.shared.ui.pages.DragValue
import kotlin.math.roundToInt

/**
 * 侧滑动作容器：内容左滑露出末尾按钮，点击后回弹并回调动作。
 *
 * 通知历史、文件传输历史与超级岛历史共用本容器；动作默认是删除，
 * 取消传输等同类动作只换图标与配色。
 *
 * @param itemKey 条目键；键变化时重建拖动状态，避免复用旧条目的偏移。
 * @param deleteWidthPx 动作区像素宽度。
 * @param deleteWidth 动作区宽度。
 * @param onDelete 点击动作按钮的回调。
 * @param icon 动作按钮图标。
 * @param actionLabel 动作按钮的无障碍描述。
 * @param actionColor 动作按钮底色。
 * @param content 条目内容。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SwipeToDeleteContainer(
    itemKey: Any,
    deleteWidthPx: Float,
    deleteWidth: Dp,
    onDelete: () -> Unit,
    icon: ImageVector,
    actionLabel: String,
    actionColor: Color,
    content: @Composable BoxScope.() -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    val state =
        remember(itemKey) {
            AnchoredDraggableState(initialValue = DragValue.Center)
        }
    val anchors =
        remember(itemKey, deleteWidthPx) {
            DraggableAnchors {
                DragValue.Center at 0f
                DragValue.End at -deleteWidthPx
            }
        }
    val offset = rememberSwipeOffset(state, anchors, deleteWidthPx)

    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .anchoredDraggable(state = state, orientation = Orientation.Horizontal)
                    .offset { IntOffset(offset.roundToInt(), 0) },
            content = content,
        )
        if (state.currentValue == DragValue.End) {
            DeleteButton(
                onClick = {
                    coroutineScope.launch { state.snapTo(DragValue.Center) }
                    onDelete()
                },
                modifier =
                    Modifier
                        .align(Alignment.CenterEnd)
                        .width(deleteWidth)
                        .fillMaxHeight(),
                icon = icon,
                contentDescription = actionLabel,
                color = actionColor,
            )
        }
    }
}

/** 同步拖动锚点并计算内容偏移量。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun rememberSwipeOffset(
    state: AnchoredDraggableState<DragValue>,
    anchors: DraggableAnchors<DragValue>,
    deleteWidthPx: Float,
): Float {
    LaunchedEffect(state, anchors) {
        state.updateAnchors(anchors)
    }
    return remember(state.currentValue, state.offset) {
        when {
            state.currentValue == DragValue.End -> -deleteWidthPx
            state.offset.isNaN() -> 0f
            else -> state.offset
        }
    }
}
