package com.xzyht.notifyrelay.shared.ui.common.runtime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/** 一组语义化触感反馈；无触感能力的平台实现为空动作。 */
@Immutable
data class AppHaptics(
    val confirm: () -> Unit,
    val contextClick: () -> Unit,
    val gestureEnd: () -> Unit,
    val gestureThresholdActivate: () -> Unit,
    val keyboardTap: () -> Unit,
    val longPress: () -> Unit,
    val reject: () -> Unit,
    val segmentFrequentTick: () -> Unit,
    val segmentTick: () -> Unit,
    val textHandleMove: () -> Unit,
    val toggleOff: () -> Unit,
    val toggleOn: () -> Unit,
    val virtualKey: () -> Unit,
)

/** 取当前平台的触感反馈实现。 */
@Composable
fun rememberAppHaptics(): AppHaptics {
    val hapticFeedback = LocalHapticFeedback.current
    return remember(hapticFeedback) {
        AppHaptics(
            confirm = { hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm) },
            contextClick = { hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick) },
            gestureEnd = { hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureEnd) },
            gestureThresholdActivate = { hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) },
            keyboardTap = { hapticFeedback.performHapticFeedback(HapticFeedbackType.KeyboardTap) },
            longPress = { hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress) },
            reject = { hapticFeedback.performHapticFeedback(HapticFeedbackType.Reject) },
            segmentFrequentTick = { hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) },
            segmentTick = { hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentTick) },
            textHandleMove = { hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove) },
            toggleOff = { hapticFeedback.performHapticFeedback(HapticFeedbackType.ToggleOff) },
            toggleOn = { hapticFeedback.performHapticFeedback(HapticFeedbackType.ToggleOn) },
            virtualKey = { hapticFeedback.performHapticFeedback(HapticFeedbackType.VirtualKey) },
        )
    }
}
