package com.xzyht.notifyrelay.base.log

import co.touchlab.kermit.Severity
import co.touchlab.kermit.Logger as KermitLogger

/**
 * 全仓统一日志门面，输出委托给 Kermit。
 *
 * 级别状态（currentLevel）与过滤通知日志开关在此持有；对外 API 为 5 个级别 × 2 个重载。
 * 平台输出走全局 Kermit Logger 并受 currentLevel 过滤；文件通道由 [LogFileStore] 持有独立
 * Logger，记录全部级别，不受 currentLevel 影响，供现场取证。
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
        set(value) {
            field = value
            KermitLogger.setMinSeverity(value.toSeverity())
        }

    // 过滤通知日志开关（默认开启）
    var enableFilteredNotificationLog = true

    init {
        KermitLogger.setMinSeverity(currentLevel.toSeverity())
    }

    fun v(
        tag: String,
        message: String,
    ) {
        KermitLogger.v(messageString = message, tag = tag)
        LogFileStore.write(Severity.Verbose, message, tag, null)
    }

    fun v(
        tag: String,
        message: String,
        throwable: Throwable,
    ) {
        KermitLogger.v(messageString = message, throwable = throwable, tag = tag)
        LogFileStore.write(Severity.Verbose, message, tag, throwable)
    }

    fun d(
        tag: String,
        message: String,
    ) {
        KermitLogger.d(messageString = message, tag = tag)
        LogFileStore.write(Severity.Debug, message, tag, null)
    }

    fun d(
        tag: String,
        message: String,
        throwable: Throwable,
    ) {
        KermitLogger.d(messageString = message, throwable = throwable, tag = tag)
        LogFileStore.write(Severity.Debug, message, tag, throwable)
    }

    fun i(
        tag: String,
        message: String,
    ) {
        KermitLogger.i(messageString = message, tag = tag)
        LogFileStore.write(Severity.Info, message, tag, null)
    }

    fun i(
        tag: String,
        message: String,
        throwable: Throwable,
    ) {
        KermitLogger.i(messageString = message, throwable = throwable, tag = tag)
        LogFileStore.write(Severity.Info, message, tag, throwable)
    }

    fun w(
        tag: String,
        message: String,
    ) {
        KermitLogger.w(messageString = message, tag = tag)
        LogFileStore.write(Severity.Warn, message, tag, null)
    }

    fun w(
        tag: String,
        message: String,
        throwable: Throwable,
    ) {
        KermitLogger.w(messageString = message, throwable = throwable, tag = tag)
        LogFileStore.write(Severity.Warn, message, tag, throwable)
    }

    fun e(
        tag: String,
        message: String,
    ) {
        KermitLogger.e(messageString = message, tag = tag)
        LogFileStore.write(Severity.Error, message, tag, null)
    }

    fun e(
        tag: String,
        message: String,
        throwable: Throwable,
    ) {
        KermitLogger.e(messageString = message, throwable = throwable, tag = tag)
        LogFileStore.write(Severity.Error, message, tag, throwable)
    }
}

private fun Logger.Level.toSeverity(): Severity =
    when (this) {
        Logger.Level.VERBOSE -> Severity.Verbose
        Logger.Level.DEBUG -> Severity.Debug
        Logger.Level.INFO -> Severity.Info
        Logger.Level.WARN -> Severity.Warn
        Logger.Level.ERROR -> Severity.Error
        // 门面不输出 Assert，NONE 因此丢弃全部平台输出
        Logger.Level.NONE -> Severity.Assert
    }
