# `:base`

跨端基础设施层。平台无关代码在 `base/src/commonMain/`，Android 平台工具在 `base/src/androidMain/`，JVM 实现在 `base/src/jvmMain/`。

## 层

按引用路径分组，组内每项只列职责与关键归属：

| 包 | 职责 |
|---|---|
| `com.xzyht.notifyrelay.base.log` | `Logger` 统一日志门面，平台输出经全局 Kermit Logger 按级别过滤；`LogFileStore` 用独立 Kermit Logger 承载全量滚动文件通道并提供存储信息，`LogExport` 的 `zipLogShards` 导出归档 |
| `com.xzyht.notifyrelay.base.util.time` | `Clock`、`TimerClock`、`TimestampFormatter`、`currentZoneOffsetMinutes` 时间基准，`MeasureTime` 耗时度量，`PlaybackProgress` / `PlaybackPosition` / `PlaybackDriftGuard` 播放进度推算 |
| `com.xzyht.notifyrelay.base.util.image` | `ImageDecoding` 解码入口，`SuperIslandImageUtils` 超级岛图片处理 |
| `com.xzyht.notifyrelay.base.util.text` | `TextUtils` 文本转义，`ColorUtils` 颜色解析（唯一来源），`DataUrlUtils` data URL 规范化，`DigestUtils` 摘要，`VersionUtils` 版本比较 |
| `com.xzyht.notifyrelay.base.util` | `findLanIpv4` 选取首个启用接口的站点本地 IPv4 与接口名 |
| `com.xzyht.notifyrelay.base.config` | `FilterConfigDefaults` 过滤配置默认值 |
| `com.xzyht.notifyrelay.base.platform` | `PlatformInfo` 平台标识 |
| `com.xzyht.notifyrelay.base`（根） | `SuperIslandStorageKeys` 与 `SuperIslandVolatileFields` 为超级岛跨模块常量 |

Android 平台工具（`Context`/`PackageManager`/`Bitmap`/`Window`/`Keystore` 等）位于 `androidMain`，包含 `PermissionHelper`、`IntentUtils`、`ThemeSettingsManager`、`ServiceManager`、`SecureKeyStorage`、`DeviceUtils`、`BatteryUtils`、`ClipboardUtils`、`SystemBarUtils`、`AppListHelper` 与 `GuidePermissionRequester`。`image/ImageUtils.kt` 聚合位图与 Coil 加载，其 `isDataUrl`/`cleanDataUrl`/`parseColor`/`unescapeHtml` 委托 `com.xzyht.notifyrelay.base.util.text` 的 `DataUrlUtils` / `ColorUtils` / `TextUtils`；`SecureKeyStorage` 经 Tink 加密并兼容旧密文。

## 约束

- 颜色解析统一走 `ColorUtils.parseColor`；上层模块不得另写十六进制解析。
- `SuperIslandStorageKeys` 的字符串值是已发布持久化契约，不可改动。
- 日志统一用 `com.xzyht.notifyrelay.base.log.Logger`，平台输出与文件输出分离：`currentLevel` 只过滤平台输出，Kermit `RollingFileLogWriter` 文件通道记录全部级别，供现场取证。
