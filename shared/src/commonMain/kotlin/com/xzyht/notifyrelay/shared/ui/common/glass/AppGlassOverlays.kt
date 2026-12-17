package com.xzyht.notifyrelay.shared.ui.common.glass

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.shared.ui.common.preference.appDialogMotion
import com.xzyht.notifyrelay.shared.ui.common.preference.appSheetMotion
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.layout.BottomSheetDefaults
import top.yukonga.miuix.kmp.layout.DialogDefaults
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.overlay.OverlayDialog

/**
 * 弹窗。
 *
 * 玻璃开关开启时用 [GlassDialog]，读取页面采样源并排除弹窗遮罩与 popup host；没有采样源时
 * 回落到不透明填充。关闭时用普通 [OverlayDialog]。两者都属 overlay 系，依赖 Scaffold 提供的
 * popup host 承载：调用必须位于 Scaffold 内，否则弹窗内容不渲染。
 *
 * 弹窗内容自带 [AppGlass.LocalBackdrop] 分发：弹窗内的 [AppDialogButton] 等表面与弹窗共享同
 * 一采样源，弹窗自身不在该源的录制范围内，因此不会自采样。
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
    summary: String? = null,
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit,
) {
    if (AppGlass.LocalEnabled.current) {
        val appearance = AppGlass.LocalAppearance.current
        val backdrop = AppGlass.LocalBackdrop.current
        GlassDialog(
            show = show,
            onDismissRequest = onDismissRequest,
            backdrop = backdrop,
            title = title,
            summary = summary,
            material = appearance.material(dialog = true),
            content = {
                CompositionLocalProvider(
                    AppGlass.LocalBackdrop provides backdrop,
                    AppGlass.LocalRecordingBackdrops provides emptyList(),
                ) {
                    content()
                }
            },
        )
    } else {
        OverlayDialog(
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
}

/**
 * 底部抽屉。
 *
 * 玻璃开关开启时用 [GlassBottomSheet]，读取页面采样源并排除抽屉遮罩与 popup host；
 * 关闭时用普通 [OverlayBottomSheet]。两者都属 overlay 系，依赖 Scaffold 提供的 popup host
 * 承载：调用必须位于 Scaffold 内，否则抽屉内容不渲染。
 *
 * @param show 是否显示。
 * @param title 标题；null 表示不显示。
 * @param onDismissRequest 请求关闭时的回调。
 * @param progressiveBlur 保留参数：普通形态无渐进模糊头部。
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
    if (AppGlass.LocalEnabled.current) {
        val appearance = AppGlass.LocalAppearance.current
        val backdrop = AppGlass.LocalBackdrop.current
        GlassBottomSheet(
            show = show,
            onDismissRequest = onDismissRequest,
            backdrop = backdrop,
            title = title,
            material = appearance.material(dialog = true),
            progressiveBlur = progressiveBlur || appearance.progressiveBlur,
            headerBottomContent = headerBottomContent,
            scrollOffset = scrollOffset,
            content = { padding ->
                CompositionLocalProvider(
                    AppGlass.LocalBackdrop provides backdrop,
                    AppGlass.LocalRecordingBackdrops provides emptyList(),
                ) {
                    content(padding)
                }
            },
        )
    } else {
        OverlayBottomSheet(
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
}
