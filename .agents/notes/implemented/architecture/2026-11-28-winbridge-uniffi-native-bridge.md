# Agent Note: Windows 原生实现迁入 WinBridge 并改用 UniFFI

Status: implemented

## Problem

桌面端的 Windows 原生能力（系统媒体会话、本机通知、系统声音采集、共享目标入口）原先放在子模块 `desktop/smtc-rust`，经手写 JNI 导出：Kotlin 侧是 `wtf.magma.audio.SMTCLoader` 的 8 个 `external fun`，Rust 侧是 `Java_wtf_magma_audio_SMTCLoader_*` 符号，跨语言结构靠「管道符拼接的标题串」「`\u{1}` 分隔的通知记录」「`[采样率, 声道数]` 整型数组」约定。两侧任一处漂移都不报错：库名不符只在运行时抛 `UnsatisfiedLinkError`，字段顺序不符则静默丢字段。子模块也已更名为 `NotifyRelay/WinBridge`、默认分支改为 `main`，目录名与仓库语义不再对应。

## Decision

子模块路径改为 `desktop/winbridge`，crate 名 `winbridge`，动态库名 `winbridge.dll`；导出面改用 UniFFI：`src/api/` 里的 `WinBridge` 对象承载四个领域的方法，`LogSink` 与 `PcmSink` 是回调接口，媒体快照、本机通知、采集格式为 `#[derive(uniffi::Record)]`，播放状态为 `#[derive(uniffi::Enum)]` 的 `PlaybackStatus`，失败为 `#[derive(uniffi::Error)]` 的 `WinBridgeError`。手写 JNI（`src/jni.rs`、`src/log_sink.rs`）与 `wtf.magma.audio` 包一并删除。

绑定与电池库走同一条链路：`:desktop:winbridgeBuild` 产出动态库，`:desktop:uniffiWinbridgeBindgen` 依子模块 `uniffi.toml`（`package_name = notifyrelay.winbridge.ffi`、`cdylib_name = winbridge`、`kotlin_multiplatform = true`、`kotlin_targets = ["jvm"]`）生成到 `desktop/build/generated/uniffi-winbridge`，分别注册进 commonMain 与 jvmMain。UniFFI 版本锁定 `=0.29.4`，与 Gobley 0.3.7 内置的 `uniffi_bindgen` 精确一致。

平台侧单点入口是 `platform/WinBridgeNative.kt`：库加载失败或单次调用失败都折算为「本轮无数据」，调用方（`DesktopMediaSessionSource`、`DesktopNotificationCollector`、`DesktopPcmCapture`、`DesktopMediaControlPort`、`Main` 的日志安装）不再各自判断库是否可用。

## Alternatives considered

**保留 JNI，只改目录与仓库地址。** 目录更名是纯机械改动，改完即可编译；但 JNI 的全部跨语言约定（符号名、分隔符格式、整型数组位置含义）仍靠两侧人工同步，且它与本项目其余两个 Rust 库（`notify-relay-core`、`device-battery-lib`）的绑定方式不一致——同一份构建脚本里并存两条绑定链路。

**同时给共享目标入口加 UniFFI 导出。** 入口可执行程序由 MSIX 清单直接拉起，只读一次激活上下文后转发命令行，不经 JVM；为它加导出面没有调用方。

**保留 `LogSink` 之外的 C 风格日志回调。** 日志转发需要跨线程回调平台对象，UniFFI 的 `callback_interface` 已提供 `Send + Sync` 约束下的同形能力，另留一条 `extern "C"` 路径会让全局 logger 的回调槽位有两个写入者。

## Consequences

绑定生成成为编译前置：`compileKotlinJvm` 依赖 `uniffiWinbridgeBindgen`，后者依赖动态库；改动 Rust 导出面必须重新生成绑定，直接改生成物会在下次构建被覆盖。生成代码带入 2 条模板自有的 `Expression is unused` 警告，与电池库同一基线。

媒体快照改为结构化字段后，标题含 `|` 不再需要「从两端解析」的兜底逻辑；封面从 base64 字符串变为 `ByteArray`，data URL 的编码只在平台侧发生一次。播放状态由整型常量改为枚举，`4 = Playing` 这类取值含义不再需要平台侧注释维护。

库名与导出面的漂移由 UniFFI 的契约版本与校验和检查在加载时暴露，取代原先的静默失败。