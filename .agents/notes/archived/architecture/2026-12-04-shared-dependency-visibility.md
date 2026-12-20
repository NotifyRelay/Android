# Agent Note: 共享界面的跨层依赖可见性

Status: implemented
Archived: 2026-12-04

## Problem

`:shared` 依赖 `:data` 与 `:superislandui`，但两处依赖的可见性需求相反：`ui/port` 的接口签名里出现 `notifyrelay.data.config.ScrcpySettings`、`SuperIslandMirrorFilterEntity` 等类型，消费方实现这些端口时必须能解析它们；而 `:superislandui` 只被 `MusicControlPage` 当作 Compose 函数调用，类型不进入任何公开签名。

同时 `:app` 直接 import 了 142 处 `notifyrelay.domain` 类型，却从未声明 `:domain` 依赖——它靠 `:shared` 的 `api(project(":domain"))` 传递可见。依赖关系于是写在别处，构建脚本读不出真实拓扑。

## Decision

`:app` 显式声明 `implementation(project(":domain"))`。

`:shared` 对 `:data` 从 `implementation` 改为 `api`：`ScrcpySettings` 出现在 `ScrcpySettingsPort` / `ScrcpySessionPort` 的方法签名上，`StoredFileTransferHistoryPort` 的签名里出现 `FileTransferHistoryEntity` 与 `FileTransferHistoryStore`。用 `implementation` 时这两个端口无法被 `:app` 与 `:desktop` 实现，只能靠消费方各自再声明一次 `:data`，那会把同一个事实写到三个构建脚本里。

`:shared` 对 `:superislandui` 保持 `implementation`：唯一的跨层调用是 `MusicControlPage` 使用 `MediaIslandCompose` 与 `MediaSessionData`，两者都不出现在 `:shared` 的公开签名上。

## Alternatives considered

**把 `ScrcpySettings` 等配置模型上提到 `:domain`。** 这才是消除泄漏的正解，让 `ui/port` 的签名只引用领域类型。但 `ScrcpySettings` 带 `@Serializable` 与 `@SerialName` 的持久化键名，与 `ScrcpySettingsStore` 的 JSON 文档是一体；上提会连带迁走存储实现，超出本次包结构重构的范围。

**让 `:app` 与 `:desktop` 各自声明 `:data`。** 能编译通过，但把「`ui/port` 依赖 `:data` 类型」这一个事实复制到两个构建脚本，将来降级时漏改一处就会在编译期以外的地方失效。

**`:shared` 对 `:superislandui` 也用 `api`。** 两个依赖用同一种写法看起来一致，但会凭空扩大 `:superislandui` 的可见性，让 `:app` 与 `:desktop` 可以绕过 `:shared` 直接引用岛渲染的内部类型。

## Consequences

两个构建脚本现在能读出真实的模块拓扑：读 `app/build.gradle.kts` 就知道它依赖 `:domain`，读 `shared/build.gradle.kts` 就知道 `:data` 的类型会外溢。代价是 `:shared` 的 `:data` 依赖被固定为 `api`，在 `ui/port` 契约收敛到 `:domain` 之前不能降回 `implementation`；这条泄漏因此被显式记下来，而不是藏在传递依赖里。
