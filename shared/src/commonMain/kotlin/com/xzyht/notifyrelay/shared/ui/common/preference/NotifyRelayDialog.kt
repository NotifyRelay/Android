package com.xzyht.notifyrelay.shared.ui.common.preference

import androidx.compose.runtime.Composable
import com.xzyht.notifyrelay.shared.ui.common.glass.AppDialog

/**
 * 本模块的统一弹窗外壳。
 *
 * 转发到 [AppDialog]，与其余弹窗共用同一套玻璃分流逻辑。
 *
 * @param show 是否显示。
 * @param title 标题。
 * @param summary 副标题；null 表示不显示。
 * @param onDismissRequest 请求关闭时的回调。
 * @param content 弹窗内容。
 */
@Composable
fun NotifyRelayDialog(
    show: Boolean,
    title: String,
    summary: String?,
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit,
) {
    AppDialog(
        show = show,
        title = title,
        summary = summary,
        onDismissRequest = onDismissRequest,
        content = content,
    )
}
