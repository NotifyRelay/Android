package com.xzyht.notifyrelay.base.log

import co.touchlab.kermit.Severity
import co.touchlab.kermit.io.RollingFileLogWriter
import co.touchlab.kermit.io.RollingFileLogWriterConfig
import kotlinx.io.files.Path
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * 日志门面与滚动文件通道的集成验证。
 *
 * 全局日志配置只安装一次，因此安装、写入、级别过滤与导出在同一用例内顺序执行。
 * 验证平台输出与文件输出分开：文件通道记录全部级别，currentLevel 只过滤平台输出。
 */
class LoggerFileSinkTest {
    @Test
    fun writesFiltersAndExportsShards() {
        val dir = Files.createTempDirectory("notifyrelay-log-test").toFile()
        try {
            LogFileStore.install(dir.absolutePath, maxFileBytes = 256, shardCount = 3)

            Logger.i("Test", "info-message")
            Logger.d("Test", "debug-message")
            Logger.i("Test", "line1\nline2")
            assertTrue(
                waitUntil {
                    val text = readAllText(dir)
                    text.contains("info-message") && text.contains("debug-message") && text.contains("line1\\nline2")
                },
                "文件通道应记录全部级别，不受默认 INFO 过滤",
            )
            val text = readAllText(dir)
            val isoPattern = Regex("""\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.\d+(Z|[+-]\d{2}:\d{2}) (INFO|DEBUG|VERBOSE|WARN|ERROR|ASSERT) Test thread=\S+ """)
            assertTrue(isoPattern.containsMatchIn(text), "文件行应包含 ISO-8601 带时区时间、级别、标签与线程: $text")
            assertTrue(text.lines().any { it.contains("line1\\nline2") }, "消息内换行应转义为单行: $text")

            Logger.currentLevel = Logger.Level.NONE
            Logger.e("Test", "error-after-none")
            assertTrue(
                waitUntil { readAllText(dir).contains("error-after-none") },
                "NONE 只关闭平台输出，文件通道仍应落盘",
            )

            Logger.currentLevel = Logger.Level.VERBOSE
            Logger.d("Test", "debug-after-verbose")
            assertTrue(waitUntil { readAllText(dir).contains("debug-after-verbose") }, "VERBOSE 级别应放行 DEBUG")

            val info = assertNotNull(LogFileStore.storageInfo())
            assertEquals(dir.absolutePath, info.directory)
            assertEquals(256L, info.maxFileBytes)
            assertEquals(3, info.maxFileCount)
            assertTrue(info.fileCount >= 1, "应统计到至少一个分片")

            val archive = File(dir, "export.zip")
            assertTrue(zipLogShards(dir.absolutePath, archive.absolutePath), "存在分片时导出应成功")
            ZipFile(archive).use { zip ->
                val names =
                    zip
                        .entries()
                        .asSequence()
                        .map { it.name }
                        .toList()
                assertTrue(names.contains("app.log"), "归档应包含主分片: $names")
                assertTrue(names.none { it.endsWith(".zip") }, "归档不应把自身打包进去: $names")
            }
        } finally {
            Logger.currentLevel = Logger.Level.INFO
            dir.deleteRecursively()
        }
    }

    @Test
    fun rollingUsesKermitShardNamesWithinLimit() {
        val dir = Files.createTempDirectory("notifyrelay-log-roll-test").toFile()
        try {
            // 独立实例验证滚动，不占用全局安装点
            val writer =
                RollingFileLogWriter(
                    RollingFileLogWriterConfig(
                        logFileName = "app",
                        logFilePath = Path(dir.absolutePath),
                        rollOnSize = 64,
                        maxLogFiles = 3,
                    ),
                )
            repeat(12) { index ->
                writer.log(Severity.Info, "rolling-message-$index-padding-to-exceed-size", "Roll", null)
            }
            assertTrue(
                waitUntil {
                    val names = dir.list()?.toSet().orEmpty()
                    names.contains("app.log") && names.contains("app-1.log") && names.size >= 2
                },
                "滚动后应生成 app.log 与 app-1.log: ${dir.list()?.toList()}",
            )
            assertTrue(waitUntil { (dir.list()?.size ?: 0) <= 3 }, "分片数量不应超过 maxLogFiles")
            val names = dir.list()?.toSet().orEmpty()
            assertTrue(names.all { isLogShardName(it) }, "滚动分片名应可被导出与统计识别: $names")
        } finally {
            dir.deleteRecursively()
        }
    }

    private fun readAllText(dir: File): String =
        dir
            .listFiles { file -> file.isFile && isLogShardName(file.name) }
            ?.sortedBy { it.name }
            ?.joinToString("\n") { it.readText() }
            .orEmpty()

    private fun readText(
        dir: File,
        name: String,
    ): String = File(dir, name).takeIf { it.isFile }?.readText().orEmpty()

    private fun waitUntil(
        timeoutMs: Long = 3_000,
        condition: () -> Boolean,
    ): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return true
            Thread.sleep(50)
        }
        return condition()
    }
}
