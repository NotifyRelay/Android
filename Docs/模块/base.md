# `:base`

跨端基础设施层。平台无关代码在 `base/src/commonMain/`，Android 平台工具在 `base/src/androidMain/`，JVM 实现在 `base/src/jvmMain/`。

## 层

按引用路径分组，组内每项只列职责与关键归属：

| 包 | 职责 |
|---|---|
| `notifyrelay.base.log` | `Logger` 统一日志出口；`LogFileStore` 负责分片落盘与保留，`LogExport` 导出归档 |
| `notifyrelay.base.util` | 平台无关工具：`Clock`/`TimeZone`/`TimestampFormatter` 时间，`DigestUtils` 摘要，`TextUtils` 文本转义，`ColorUtils` 颜色解析（唯一来源），`DataUrlUtils` data URL 编解码，`TimerClock`/`PlaybackProgress`/`PlaybackPosition`/`PlaybackDriftGuard` 计时与进度，`BatteryIconConverter` 电量字形与颜色，`MeasureTime` 耗时度量 |
| `notifyrelay.base.config` | `FilterConfigDefaults` 过滤配置默认值 |
| `notifyrelay.base.platform` | `PlatformInfo` 平台标识 |
| `notifyrelay.base`（根） | `SuperIslandStorageKeys` 与 `SuperIslandVolatileFields` 为超级岛跨模块常量 |

Android 平台工具（`Context`/`PackageManager`/`Bitmap`/`Window`/`Keystore` 等）位于 `androidMain`，包含 `PermissionHelper`、`IntentUtils`、`ThemeSettingsManager`、`ServiceManager`、`SecureKeyStorage`、`DeviceUtils`、`BatteryUtils`、`ClipboardUtils`、`SystemBarUtils`、`AppListHelper` 与 `GuidePermissionRequester`。`image/ImageUtils.kt` 聚合位图与 Coil 加载，其 `isDataUrl`/`cleanDataUrl`/`parseColor`/`unescapeHtml` 委托 `notifyrelay.base.util.DataUrlUtils`/`ColorUtils`/`TextUtils`。

## 约束

- 颜色解析统一走 `ColorUtils.parseColor`；上层模块不得另写十六进制解析。
- `SuperIslandStorageKeys` 的字符串值是已发布持久化契约，不可改动。
- 日志统一用 `notifyrelay.base.log.Logger`，文件输出由 `LogFileStore` 承担。
