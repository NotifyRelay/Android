package notifyrelay.shared.ui.dialog

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
 * @param show 是否显示。
 * @param title 标题；null 表示不显示。
 * @param onDismissRequest 请求关闭时的回调。
 * @param content 抽屉内容。
 */
@Composable
fun AppBottomSheet(
    show: Boolean,
    title: String?,
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit,
) {
    val backdrop = LocalGlassBackdrop.current
    if (backdrop != null) {
        GlassBottomSheet(
            onDismissRequest = onDismissRequest,
            show = show,
            backdrop = backdrop,
            title = title,
            content = { content() },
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
        content = { content() },
    )
}
