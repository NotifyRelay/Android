package notifyrelay.shared.ui.dialog

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.layout.BottomSheetDefaults
import top.yukonga.miuix.kmp.layout.DialogDefaults
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import top.yukonga.miuix.kmp.window.WindowDialog

/**
 * 弹窗。
 *
 * 玻璃采样只发生在底栏，弹窗不做采样分流：被录制的页面子树里再叠加取景层
 * 会让同一次绘制读取自身。表面始终由 miuix 的窗口弹窗绘制。
 *
 * @param show 是否显示。
 * @param title 标题；null 表示不显示。
 * @param summary 副标题；null 表示不显示。
 * @param onDismissRequest 请求关闭时的回调。
 * @param content 弹窗内容。
 */
@Composable
fun AppDialog(
    show: Boolean,
    title: String?,
    summary: String?,
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit,
) {
    WindowDialog(
        show = show,
        modifier = Modifier,
        title = title,
        titleColor = DialogDefaults.titleColor(),
        summary = summary,
        summaryColor = DialogDefaults.summaryColor(),
        backgroundColor = DialogDefaults.backgroundColor(),
        enableWindowDim = true,
        onDismissRequest = onDismissRequest,
        onDismissFinished = null,
        outsideMargin = DialogDefaults.outsideMargin,
        insideMargin = DialogDefaults.insideMargin,
        defaultWindowInsetsPadding = true,
        motion = appDialogMotion(),
        content = { content() },
    )
}

/**
 * 底部抽屉。
 *
 * 与 [AppDialog] 相同，不做玻璃采样分流；动效随玻璃开关切换。
 *
 * @param show 是否显示。
 * @param title 标题；null 表示不显示。
 * @param onDismissRequest 请求关闭时的回调。
 * @param progressiveBlur 保留参数：非玻璃表面无渐进模糊头部。
 * @param headerBottomContent 头部标题下方的固定内容。
 * @param scrollOffset 内容滚动偏移（像素）；为 null 时由嵌套滚动自动跟踪。
 * @param content 抽屉内容。
 */
@Composable
fun AppBottomSheet(
    show: Boolean,
    title: String?,
    onDismissRequest: () -> Unit,
    progressiveBlur: Boolean = false,
    headerBottomContent: @Composable () -> Unit = {},
    scrollOffset: (() -> Float)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    WindowBottomSheet(
        show = show,
        modifier = Modifier,
        title = title,
        backgroundColor = BottomSheetDefaults.backgroundColor(),
        enableWindowDim = true,
        cornerRadius = BottomSheetDefaults.cornerRadius,
        sheetMaxWidth = BottomSheetDefaults.maxWidth,
        onDismissRequest = onDismissRequest,
        onDismissFinished = null,
        outsideMargin = BottomSheetDefaults.outsideMargin,
        insideMargin = BottomSheetDefaults.insideMargin,
        defaultWindowInsetsPadding = true,
        dragHandleColor = BottomSheetDefaults.dragHandleColor(),
        allowDismiss = true,
        enableNestedScroll = true,
        motion = appSheetMotion(),
        content = { content(PaddingValues(0.dp)) },
    )
}
