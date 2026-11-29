package notifyrelay.shared.ui.dialog

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import notifyrelay.shared.ui.common.LocalGlassBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.layout.BottomSheetDefaults
import top.yukonga.miuix.kmp.layout.DialogDefaults
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import top.yukonga.miuix.kmp.window.WindowDialog

/**
 * 按玻璃开关分流的弹窗。
 *
 * 宿主提供了采样源（玻璃渲染开启）时用 [GlassDialog]，否则用 [WindowDialog]。
 * 两者参数取各自默认值，动效随玻璃开关切换。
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
    val backdrop = LocalGlassBackdrop.current
    if (backdrop != null) {
        GlassDialog(
            onDismissRequest = onDismissRequest,
            show = show,
            backdrop = backdrop,
            title = title,
            summary = summary,
            content = { content() },
        )
        return
    }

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
 * 按玻璃开关分流的底部抽屉。
 *
 * 宿主提供了采样源（玻璃渲染开启）时用 [GlassBottomSheet]，否则用 [WindowBottomSheet]。
 * 两者参数取各自默认值，动效随玻璃开关切换。
 *
 * 玻璃形态支持渐进模糊头部：头部浮在内容之上，内容滚动时头部出现渐进模糊带。
 * 此时 [headerBottomContent] 贴在标题下方，[content] 收到的内边距需应用到滚动容器，
 * 使初始内容避开浮起的头部。
 *
 * @param show 是否显示。
 * @param title 标题；null 表示不显示。
 * @param onDismissRequest 请求关闭时的回调。
 * @param progressiveBlur 玻璃形态下是否启用渐进模糊头部。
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
    val backdrop = LocalGlassBackdrop.current
    if (backdrop != null) {
        GlassBottomSheet(
            onDismissRequest = onDismissRequest,
            show = show,
            backdrop = backdrop,
            title = title,
            progressiveBlur = progressiveBlur,
            headerBottomContent = headerBottomContent,
            scrollOffset = scrollOffset,
            content = { padding -> content(padding) },
        )
        return
    }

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
