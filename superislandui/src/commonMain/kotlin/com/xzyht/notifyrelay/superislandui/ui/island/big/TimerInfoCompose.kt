package com.xzyht.notifyrelay.superislandui.ui.island.big

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.xzyht.notifyrelay.superislandui.island.model.component.TimerInfo
import com.xzyht.notifyrelay.superislandui.ui.island.common.IslandMetrics
import com.xzyht.notifyrelay.superislandui.ui.island.common.rememberTimerText
import top.yukonga.miuix.kmp.basic.Text

/**
 * 计时器信息Compose组件（简化）
 */
@Composable
fun TimerInfoCompose(timerInfo: TimerInfo) {
    Column {
        Text(
            text = rememberTimerText(timerInfo),
            fontSize = IslandMetrics.TITLE_FONT,
            color = Color.White,
        )
    }
}
