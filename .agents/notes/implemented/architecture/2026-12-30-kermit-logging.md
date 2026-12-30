# Agent Note: 日志基建迁移到 Kermit

Status: implemented

## Problem

`:base` 的日志基建由自建门面、Android 侧 Timber 双 Tree 与 JVM 侧手写 stdout/stderr 分发、JDK `FileHandler` 滚动文件通道组成，平台差异与日志级别过滤需要各自维护一份。日志级别只作用于控制台通道，文件通道始终写入全部级别，开发者模式设置级别或关闭日志无法减少落盘；全局 `SimpleDateFormat` 在多线程写入下不安全；保留天数只在安装时清理一次，与关于页展示的「保留 15 天」不一致。

## Decision

`:base` 引入 `co.touchlab:kermit:2.2.1` 与 `co.touchlab:kermit-io:2.2.1`，移除 Timber 依赖与平台 `expect/actual` 日志分发。`com.xzyht.notifyrelay.base.log.Logger` 保留为全仓唯一门面，`Level` 映射到 Kermit `Severity`，级别写入全局 `KermitLogger.setMinSeverity`，只过滤平台输出；`NONE` 映射到 `Severity.Assert`，门面不提供 Assert 级别输出。`enableFilteredNotificationLog` 仍由门面持有。门面每次调用先经全局 Kermit Logger 输出平台通道，再经 `LogFileStore.write` 写入文件通道，两条通道相互独立。

`LogFileStore.install` 把全局 Kermit Logger 的 Writer 设为 `platformLogWriter()`，并创建 `RollingFileLogWriter` 挂到独立 `KermitLogger(loggerConfigInit(fileWriter, minSeverity = Severity.Verbose))`，文件通道记录全部级别，不受 `currentLevel` 影响，供现场取证；日志目录、单分片上限与分片数配置保留在 `LogFileStore`，`storageInfo()` 扫描目录统计分片数量与总字节供关于页展示。`LogStorageInfo` 以 `maxFileCount` 取代 `retentionDays`，分片按 Kermit 的 `app.log`、`app-N.log` 命名滚动，超出 `maxLogFiles` 删除最旧分片。`zipLogShards` 与统计共用 `isLogShardName`，同时兼容 Kermit 命名与旧版 `app.log.N` 分片，排除锁文件与归档自身。平台入口 `installLoggerFileSink` 的签名与两端启动顺序不变。

## Alternatives considered

**保留自建 `FileHandler` 与平台分发，只修级别、时间格式与保留期。** 改动局限在 `:base/log`，可保留同步落盘与既有分片命名，但 Timber、平台 expect/actual、JDK 日志桥与手写格式化仍需维护，与跨端统一日志接口的目标不符。

**只替换分发层为 Kermit，文件通道继续使用自建实现。** 可控制落盘格式与同步语义，但自建滚动、清理与统计逻辑仍在，迁移收益只覆盖一半。

**用 Kermit 编译器插件裁剪日志调用。** 会移除发布构建中的日志调用，与现场取证需要完整文件日志的目标冲突。

**用单个 Kermit Logger 同时承载平台与文件 Writer。** Kermit 的全局 `minSeverity` 会同时过滤所有 Writer，开发者模式调高或关闭级别时文件通道会一起静音，取证现场拿不到完整链路。

## Consequences

文件写入改为 Kermit 的后台单线程协程与有界 Channel，日志调用不再同步等待磁盘；进程被强杀时 Channel 中最多 64 条日志可能丢失。平台输出与文件输出分离：`currentLevel` 与 `NONE` 只过滤 logcat 与 stdout/stderr，文件通道始终记录全部级别。分片文件名由 `app.log.N` 变为 `app.log`、`app-N.log`，文件行由 `FileLogFormatter` 固定为 `ISO-8601 UTC 时间 + LEVEL + tag + thread=<线程名> + 消息`（消息换行转义为 `\n`）；关于页文案改为分片数量与容量上限。Rust 日志桥转发 `module=<target> <消息>` 并在平台侧解析为标签，过滤 `mdns_sd` 与 vendor shairplay 的重复 RTSP 调试行。`RollingFileLogWriter` 没有关闭或 flush 接口，正常退出前未刷出的缓冲日志不保证落盘。

Kermit 2.2.1 传递 `kotlinx-io-core:0.8.0`、`kotlinx-datetime:0.7.0` 与 `kotlinx-coroutines-core:1.11.0`；`gradle/libs.versions.toml` 的 `timber` 条目替换为 `kermit`，与 WebDAVPass 的同步规则只约束同名 key，新 key 无需同步。

## Verification

`base/src/commonTest/.../log/LogShardNameTest.kt` 覆盖新旧分片名识别与无关文件排除；`base/src/jvmTest/.../log/LoggerFileSinkTest.kt` 覆盖默认 INFO 下文件仍记录 DEBUG、`NONE` 下文件仍落盘、VERBOSE 放行 DEBUG、`RollingFileLogWriter` 滚动命名与分片上限、`zipLogShards` 归档内容。`:base:jvmTest --tests "com.xzyht.notifyrelay.base.log.*"` 四个用例通过；`:base:compileKotlinJvm`、`:base:compileAndroidMain`、`:desktop:compileKotlinJvm` 与 `:app:compileDebugKotlin` 编译通过。真实设备上的 logcat 输出与桌面端文件落盘需在运行环境中确认。
