package com.xzyht.notifyrelay.base.log

import co.touchlab.kermit.Message
import co.touchlab.kermit.MessageStringFormatter
import co.touchlab.kermit.Severity
import co.touchlab.kermit.Tag
import co.touchlab.kermit.io.RollingFileLogWriter
import co.touchlab.kermit.io.RollingFileLogWriterConfig
import co.touchlab.kermit.loggerConfigInit
import co.touchlab.kermit.platformLogWriter
import kotlinx.io.files.Path
import java.io.File
import co.touchlab.kermit.Logger as KermitLogger

/**
 * 日志文件存储的公开信息，供关于页展示。
 *
 * @property directory 日志目录的绝对路径
 * @property fileCount 当前日志分片数量
 * @property totalBytes 全部分片占用的字节数
 * @property maxFileCount 保留的分片数量上限
 * @property maxFileBytes 单个分片的字节上限
 */
data class LogStorageInfo(
    val directory: String,
    val fileCount: Int,
    val totalBytes: Long,
    val maxFileCount: Int,
    val maxFileBytes: Long,
)

/**
 * 日志文件行格式：`yyyy-MM-dd'T'HH:mm:ss.SSSXXX LEVEL tag thread=<线程名> 消息`（时间为 ISO-8601 UTC，带 `Z` 时区标识）。
 *
 * 时间戳由 Kermit 的 [RollingFileLogWriterConfig.prependTimestamp] 以 ISO-8601 带时区格式写出；
 * 本格式化器追加级别、标签、线程名与消息，并把消息中的换行转义为字面量 `\n`，保证一条记录只占一行。
 */
internal object FileLogFormatter : MessageStringFormatter {
    override fun formatSeverity(severity: Severity): String =
        when (severity) {
            Severity.Verbose -> "VERBOSE"
            Severity.Debug -> "DEBUG"
            Severity.Info -> "INFO"
            Severity.Warn -> "WARN"
            Severity.Error -> "ERROR"
            Severity.Assert -> "ASSERT"
        }

    override fun formatTag(tag: Tag): String = tag.tag

    override fun formatMessage(
        severity: Severity?,
        tag: Tag?,
        message: Message,
    ): String {
        val thread = Thread.currentThread().name
        val singleLine =
            message.message
                .replace("\r\n", "\\n")
                .replace("\n", "\\n")
                .replace("\r", "\\n")
        val tagText = tag?.tag.orEmpty()
        val tagPart = if (tagText.isEmpty()) "" else " $tagText"
        val level = formatSeverity(severity ?: Severity.Info)
        return "$level$tagPart thread=$thread $singleLine"
    }
}

/**
 * 日志文件通道的安装与存储信息。
 *
 * 写入与滚动由 Kermit 的 [RollingFileLogWriter] 承担：`app.log` 为主分片，
 * 写满 `rollOnSize` 后按 `app-1.log`、`app-2.log` 编号滚动，超出 `maxLogFiles` 删除最旧分片。
 * 文件 Writer 挂在独立 Logger 上，固定 `minSeverity = Verbose`，与平台输出使用不同的 Logger 与级别过滤；
 * 全局 Logger 只安装 `platformLogWriter()`，由 [Logger.currentLevel] 控制平台输出。
 * 文件行由 [FileLogFormatter] 生成：时间戳带年份与时区偏移，消息中的换行转义为 `\n`，每条记录占一行。
 */
object LogFileStore {
    private const val FILE_PREFIX = "app"

    private var root: File? = null
    private var maxFileCount: Int = DEFAULT_SHARD_COUNT
    private var shardLimit: Long = DEFAULT_MAX_FILE_BYTES
    private var installed = false
    private var fileLogger: KermitLogger? = null

    /**
     * 安装日志文件通道。重复调用只生效一次。
     *
     * @param directory 日志根目录
     * @param maxFileBytes 单个分片字节上限，超出即切下一个分片
     * @param shardCount 保留的分片数量上限
     */
    @Synchronized
    fun install(
        directory: String,
        maxFileBytes: Long = DEFAULT_MAX_FILE_BYTES,
        shardCount: Int = DEFAULT_SHARD_COUNT,
    ) {
        if (installed) return
        val dir = File(directory).apply { mkdirs() }
        root = dir
        shardLimit = maxFileBytes
        maxFileCount = shardCount
        val fileWriter =
            RollingFileLogWriter(
                RollingFileLogWriterConfig(
                    logFileName = FILE_PREFIX,
                    logFilePath = Path(dir.absolutePath),
                    rollOnSize = maxFileBytes,
                    maxLogFiles = shardCount,
                ),
                FileLogFormatter,
            )
        // 平台输出只走全局 Logger；文件通道使用独立 Logger 并固定最低级别为 Verbose，记录全部级别
        KermitLogger.setLogWriters(platformLogWriter())
        fileLogger =
            KermitLogger(
                loggerConfigInit(fileWriter, minSeverity = Severity.Verbose),
                tag = "NotifyRelay",
            )
        installed = true
    }

    /** 把一条日志写入文件通道；未安装时丢弃。文件通道不受 [Logger.currentLevel] 影响。 */
    internal fun write(
        severity: Severity,
        message: String,
        tag: String,
        throwable: Throwable?,
    ) {
        fileLogger?.log(severity, tag, throwable, message)
    }

    /** 当前日志存储信息；未安装时返回 null。 */
    fun storageInfo(): LogStorageInfo? {
        val dir = root ?: return null
        val files = shardFiles(dir)
        return LogStorageInfo(
            directory = dir.absolutePath,
            fileCount = files.size,
            totalBytes = files.sumOf { it.length() },
            maxFileCount = maxFileCount,
            maxFileBytes = shardLimit,
        )
    }

    /** 当前日志分片（排除 FileHandler 遗留的锁文件）。 */
    internal fun shardFiles(dir: File): List<File> = dir.listFiles { f -> f.isFile && isLogShardName(f.name) }?.toList().orEmpty()
}

/** 日志分片文件名：`app.log`、Kermit 滚动分片 `app-N.log` 与旧版 `app.log.N`。 */
internal fun isLogShardName(name: String): Boolean = name == "app.log" || LOG_SHARD_REGEX.matches(name)

private val LOG_SHARD_REGEX = Regex("^app(?:-\\d+)?\\.log(?:\\.\\d+)?$")

/** 单分片默认上限：2 MiB。 */
const val DEFAULT_MAX_FILE_BYTES: Long = 2L * 1024 * 1024

/** 默认分片数量上限。 */
const val DEFAULT_SHARD_COUNT: Int = 8
