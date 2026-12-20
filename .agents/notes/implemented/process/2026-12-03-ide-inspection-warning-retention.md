# Agent Note: 存量 IDE 检查告警的保留类别

Status: implemented

## Problem

Android Studio 检查面板与 `ide_diagnostics` 覆盖全仓 Kotlin 源码，清理后仍有一批告警无法在不改变行为或架构的前提下消除。这些告警在仓库内没有归属记录，既容易被当成遗漏反复重查，也容易被当成死代码删除。编译器警告基线与干净取数口径是另一套机制，见[构建与验证约定](2026-10-18-build-and-verification-conventions.md)。

## Decision

保留项集中在四处结构性约束。JNA 结构体字段决定 `SYSTEM_POWER_STATUS` 与 `GUID` 的 Win32 内存布局，Kotlin 侧不读的字段仍须声明，删除会让 Win32 调用读到错位数据。`Notification.mSmallIcon` 没有公开 setter，清除小图标只能经反射。`/sdcard` 是外部存储根的旧设备别名，与 `Environment.getExternalStorageDirectory()` 并列出现在候选根列表中。单例持有 `Application` 上下文是既定归属方式，Android Lint 的 `StaticFieldLeak` 对此仍会报告。

`ListenerForegroundController` 的唤醒锁无超时、通知内启动广播接收器与静态上下文字段三条属有意设计，取舍写在类内注释，不改代码。

`ProtocolSender.sendEncrypted` 不设逐次超时：入队是同步调用，不存在可超时的等待，消息投递由 Rust 队列的重试策略负责，核心调用阻塞由 `CoreWatchdog` 的全局上限兜底。

旧存储迁移经 `LegacyStoragePortRegistry` 注入平台实现，Android 侧在 `DataLayerAndroid.initialize` 中于建库之前注册 `AndroidLegacyStoragePort`。注入必须先于数据库首次创建，否则建库回调启动的迁移协程读不到旧文件与已安装应用。

## Alternatives considered

**按文件逐条加 `@Suppress`。** 仓库禁止抑制告警，抑制还会同时隐藏同类新问题。

**删除 JNA 结构体中未被 Kotlin 读取的字段。** 字段顺序与个数决定结构体布局，删除即破坏布局。

**为含 `Array` 属性的 `data class` 补写 `equals`/`hashCode`。** 这会把数组语义从引用相等改为内容相等，改变既有相等判断，属行为变更而非清理。

## Consequences

保留项有了归属记录，后续清理不必重查，也不会把结构性字段当成死代码删除。

代价是这类告警会持续出现在检查面板里，新成员需读本文才能判断哪些可删。
