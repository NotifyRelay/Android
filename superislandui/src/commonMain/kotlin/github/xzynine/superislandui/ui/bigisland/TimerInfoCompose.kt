package github.xzynine.superislandui.ui.bigisland

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import github.xzynine.superislandui.model.component.TimerInfo
import github.xzynine.superislandui.ui.common.IslandMetrics
import github.xzynine.superislandui.ui.common.rememberTimerText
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
