package notifyrelay.shared.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 展开态设备栏的宽度。 */
internal val DevicePanelBodyWidth = 220.dp

/** 竖屏收起态设备入口按钮的最大宽度；设备名过长时在此宽度内省略，页签行保持可见。 */
internal val DevicePanelEntryMaxWidth = 160.dp

/**
 * 竖屏展开态的设备栏：覆盖在内容区左侧，与内容区等高。
 *
 * 设备列表按 [DevicePanelBodyWidth] 排版；外层宽度由伸缩动画给出，超出部分由面板裁切。
 *
 * @param width 面板当前宽度，由展开动画给出
 * @param height 面板高度，取内容区高度
 * @param content 设备列表内容
 */
@Composable
internal fun DevicePanel(
    width: Dp,
    height: Dp,
    content: @Composable () -> Unit,
) {
    val colorScheme = MiuixTheme.colorScheme
    Box(
        modifier =
            Modifier
                .width(width)
                .height(height)
                .clipToBounds()
                .background(colorScheme.background),
    ) {
        // 底栏悬浮在面板之上，列表末尾留出等高空白，避免设备过多时最后一项被遮住
        Column(
            modifier =
                Modifier
                    .requiredWidth(DevicePanelBodyWidth)
                    .fillMaxHeight()
                    .padding(bottom = BottomBarClearance),
        ) {
            content()
        }
    }
}
