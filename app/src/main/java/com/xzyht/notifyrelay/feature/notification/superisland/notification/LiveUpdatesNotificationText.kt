package com.xzyht.notifyrelay.feature.notification.superisland.notification

import androidx.core.text.HtmlCompat

/**
 * Live Updates 通知的文本处理与渠道常量。
 *
 * 标题与内容按 LEGACY 模式去除 HTML 标签并保留颜色等受支持标记；
 * 渠道 ID 唯一来源是 [NotificationGenerator.NOTIFICATION_CHANNEL_ID]。
 */
internal object LiveUpdatesNotificationText {
    /** 通知渠道 ID，唯一来源见 [NotificationGenerator.NOTIFICATION_CHANNEL_ID]。 */
    const val CHANNEL_ID = NotificationGenerator.NOTIFICATION_CHANNEL_ID

    /** 渠道显示名。 */
    const val CHANNEL_NAME = "超级岛复刻"

    /** 处理 HTML 标题和内容，返回纯文本对；缺失字段按空串处理。 */
    fun processHtmlText(
        title: String?,
        content: String?,
    ): Pair<String, String> {
        val processedTitle = HtmlCompat.fromHtml(title ?: "", HtmlCompat.FROM_HTML_MODE_LEGACY).toString()
        val processedContent = HtmlCompat.fromHtml(content ?: "", HtmlCompat.FROM_HTML_MODE_LEGACY).toString()
        return Pair(processedTitle, processedContent)
    }
}
