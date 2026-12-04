# Agent Note: scrcpy 配置模型上提到领域层

Status: implemented

## Problem

`:shared` 的 `ui/port` 里，`ScrcpySettingsPort.load` 与 `ScrcpySessionPort.startSession` 的签名直接引用 `notifyrelay.data.config.ScrcpySettings`。`:app` 与 `:desktop` 要实现这两个端口，就必须能解析 `:data` 的类型，因此 `:shared` 对 `:data` 只能用 `api`。

这让「`:shared` 依赖 `:data`」这一事实变成不可收窄的约束：即便 `:shared` 后续只在方法体内部用到 `:data`，依赖也不能降级，否则消费方立刻编译失败。模块边界因此由一处签名细节长期锁死。

## Decision

`ScrcpySettings`、`ScrcpyOptions`、`ScrcpyDefaults`、`ScrcpyPresets`、`VirtualButtonLayout`、`ScrcpyPreferenceKeys` 六个纯配置模型从 `:data` 的 `notifyrelay.data.config` 上提到 `:domain` 的 `notifyrelay.domain.feature.scrcpy.model`。`:shared` 对 `:data` 随之从 `api` 降回 `implementation`。

`:domain` 因此启用 `kotlin.serialization` 插件并用 `api` 暴露 `kotlinx-serialization-json`：`ScrcpySettings` 与 `ScrcpyDevicePreference` 带 `@Serializable` 与 `@SerialName`，键名是已发布的持久化契约，不能摘掉注解。存储实现 `ScrcpySettingsStore`、旧键搬迁 `ScrcpyLegacySettings` 与偏好键前缀逻辑留在 `:data`。

## Alternatives considered

**保留 `:shared` 对 `:data` 的 `api` 依赖，把泄漏记录在案。** 上一版记录选的就是这条：改动面最小，且能编译。但它把一处签名细节固化成模块约束，任何后续想收窄 `:shared` 边界的改动都会先撞上它。

**只给 `ui/port` 定义一套镜像模型，在端口实现处转换。** 能让签名不出现 `:data` 类型，但 `ScrcpySettings` 有 40 多个字段，镜像模型与双向转换是纯粹的手工复制，字段增删要同步三处，且转换层自己会成为新的泄漏点。

**把 `ScrcpySettingsStore` 一起上提。** 存储实现依赖 `:data` 的 `Storage`，上提会让 `:domain` 反过来依赖 `:data`，与既有分层相反。模型与存储在本次拆分中分离：模型是契约，JSON 文档的读写在 `:data`。

## Consequences

`:shared` 的公开签名里不再出现 `:data` 类型，依赖降为 `implementation`；`:app` 与 `:desktop` 无需各自声明 `:data` 就能实现 scrcpy 端口。`:domain` 承担了序列化插件与运行时依赖，这是 `:domain` 第一次引入 Kotlin 序列化。

代价有两处：`ScrcpySettings` 的字段语义现在与存储实现分处两个模块，改动字段时必须同时看 `:domain` 的模型与 `:data` 的 `ScrcpySettingsStore`；`:domain` 的 `api(libs.kotlinx.serialization.json)` 会把序列化运行时传给所有消费方，即便它们不使用。
