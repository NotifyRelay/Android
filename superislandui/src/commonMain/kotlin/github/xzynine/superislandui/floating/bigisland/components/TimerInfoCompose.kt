package github.xzynine.superislandui.floating.bigisland.components

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import github.xzynine.superislandui.floating.common.IslandMetrics
import github.xzynine.superislandui.floating.common.rememberTimerText
import github.xzynine.superislandui.model.components.TimerInfo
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
