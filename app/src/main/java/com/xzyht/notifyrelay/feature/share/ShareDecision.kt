package com.xzyht.notifyrelay.feature.share

/**
 * 分享内容的分流判定。
 *
 * 单条文本或单张图片且未超过剪贴板通道阈值时走剪贴板报文，其余走文件通道。
 * 判定不依赖 Android 框架，便于单元测试覆盖阈值边界。
 */
object ShareDecision {
    /** 剪贴板通道的载荷上限，与 core 的阈值一致（2 MiB）。 */
    const val CLIPBOARD_THRESHOLD = 2L * 1024 * 1024

    /**
     * 是否按剪贴板通道发送。
     *
     * @param text 文本内容；无文本时为 null
     * @param uriCount 附带的文件数量
     * @param mime 单个附件的 MIME；无附件时为 null
     * @param size 附件的字节数（文本形态下为文本的 UTF-8 字节数）
     */
    fun useClipboard(
        text: String?,
        uriCount: Int,
        mime: String?,
        size: Long,
    ): Boolean {
        if (uriCount == 0) {
            return !text.isNullOrEmpty() && size <= CLIPBOARD_THRESHOLD
        }
        if (uriCount == 1 && text.isNullOrEmpty()) {
            return mime?.startsWith("image/") == true && size in 1..CLIPBOARD_THRESHOLD
        }
        return false
    }
}
