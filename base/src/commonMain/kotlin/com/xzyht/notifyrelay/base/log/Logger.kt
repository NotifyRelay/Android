package com.xzyht.notifyrelay.base.log

/**
 * 全仓唯一日志入口。
 *
 * 级别状态（currentLevel）与过滤通知日志开关在此持有；输出通道由各目标源集的
 * platformLogXxx 提供，对外 API 为 5 个级别 × 2 个重载。
 */
object Logger {
    enum class Level {
        VERBOSE,
        DEBUG,
        INFO,
        WARN,
        ERROR,
        NONE,
    }

    var currentLevel = Level.INFO

    // 过滤通知日志开关（默认开启）
    var enableFilteredNotificationLog = true

    fun v(
        tag: String,
        message: String,
    ) = platformLogV(tag, message)

    fun v(
        tag: String,
        message: String,
        throwable: Throwable,
    ) = platformLogV(tag, message, throwable)

    fun d(
        tag: String,
        message: String,
    ) = platformLogD(tag, message)

    fun d(
        tag: String,
        message: String,
        throwable: Throwable,
    ) = platformLogD(tag, message, throwable)

    fun i(
        tag: String,
        message: String,
    ) = platformLogI(tag, message)

    fun i(
        tag: String,
        message: String,
        throwable: Throwable,
    ) = platformLogI(tag, message, throwable)

    fun w(
        tag: String,
        message: String,
    ) = platformLogW(tag, message)

    fun w(
        tag: String,
        message: String,
        throwable: Throwable,
    ) = platformLogW(tag, message, throwable)

    fun e(
        tag: String,
        message: String,
    ) = platformLogE(tag, message)

    fun e(
        tag: String,
        message: String,
        throwable: Throwable,
    ) = platformLogE(tag, message, throwable)
}

// 平台日志实现：throwable 为 null 时按 2 参形式输出。
internal expect fun platformLogV(
    tag: String,
    message: String,
    throwable: Throwable? = null,
)

internal expect fun platformLogD(
    tag: String,
    message: String,
    throwable: Throwable? = null,
)

internal expect fun platformLogI(
    tag: String,
    message: String,
    throwable: Throwable? = null,
)

internal expect fun platformLogW(
    tag: String,
    message: String,
    throwable: Throwable? = null,
)

internal expect fun platformLogE(
    tag: String,
    message: String,
    throwable: Throwable? = null,
)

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
