package com.xzyht.notifyrelay.base.log

/**
 * 日志行格式化：时间 + 级别字母 + tag + 消息 + 可选的异常栈。
 *
 * 两个目标共用同一格式与异常栈拼接顺序；平台只提供时间戳与栈文本。
 * 文件通道记录全部级别，不受 [Logger.currentLevel] 过滤影响。
 *
 * @param letter 级别字母（V/D/I/W/E/?）。
 * @param tag 日志 tag；为空时显示 `?`。
 * @param message 日志消息。
 * @param throwable 附带异常；为空时不追加异常栈。
 */
internal fun formatLogLine(
    letter: String,
    tag: String?,
    message: String,
    throwable: Throwable?,
): String =
    buildString {
        append(logTimestamp())
        append(' ')
        append(letter)
        append('/')
        append(tag ?: "?")
        append(": ")
        append(message)
        if (throwable != null) {
            append('\n')
            append(logStackTrace(throwable))
        }
    }

/** 当前时刻的日志时间戳：`MM-dd HH:mm:ss.SSS`，固定 US Locale。 */
internal expect fun logTimestamp(): String

/** 平台异常栈文本。 */
internal expect fun logStackTrace(throwable: Throwable): String
