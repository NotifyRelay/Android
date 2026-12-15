# `:app` — 关键类速查

本页只列 `:app` 自身的文件与类。页面、组件与 ViewModel 在 [`:shared`](shared.md)，领域模型与端口契约在 [`:domain`](domain.md)，设备状态存储与回调分发在 [`:core`](core.md) 的 `device/`。

| 包 | 类 | 职责 |
|---|---|---|
| 根 | `NotifyRelayApplication` | 应用入口：初始化数据层、注册各端口与单例 |
| `platform/util` | `ApkArchMatcher` / `LogDirectoryOpener` | 依据设备 ABI 匹配更新包；打开日志目录 |
| `platform/provider` | `LogDocumentsProvider` | 经 `DocumentsProvider` 导出日志分片 |
| `port` | 包根留组装入口 `AndroidUiPorts` / `AndroidPlatformPorts` / `ProvideGuideResources` / `ProvidePairingDependencies`；按域分子包存放 `Android*Port` | `:domain` 与 `:shared` 端口契约的安卓实现集中处；特性包只保留自身逻辑与接线 |
| `feature/sync` | `ConnectionDiscoveryManager` / `ConnectionKeepAlive` / `HeartbeatProcessor` / `MessageBuilder` / `MediaMessageBuilder` / `SuperIslandMessageBuilder` / `NotificationProcessor` / `StatusProcessor` / `SuperIslandProcessor` | 局域网发现、保活与重连、心跳、聊天与普通通知的报文构造（`MessageBuilder`），以及媒体、超级岛两类报文的构造和协议处理 |
| `feature/appslist` | `InstalledAppsRepository` / `AppIconRepository` / `AppLaunchManager`；`sync`：`AppListSyncManager` | 应用列表采集与枚举、图标缓存、跨端同步与远程拉起（枚举与标签获取工具在 `:base` 的 `AppListHelper`；置顶在 `:data`；远端列表缓存与图标同步流程在 `:core` 的 `RemoteAppsCacheCore` / `IconSyncManagerCore`） |
| `feature/clipboard` | `ClipboardSyncManager` / `ClipboardProcessor` / `ClipboardSyncReceiver` / `ClipboardSyncSwitch` / `FcitxClipboardManager` / `FcitxClipboardReceiver` | 剪贴板同步（含 Fcitx 适配）：监听即 Fcitx5 的剪贴板广播（仅条目文本非空时广播），另一条取剪贴板路径是通知点按经透明 Activity；写回文本按原样、图片写成内容 URI，超过 2 MiB 转文件通道。判定在 [`:core`](core.md) |
| `feature/share` | `ShareIntakeParser` / `ShareIntakeRouter` / `ShareDecision` / `ClipboardOversizeGuard` / `DownloadDirResolver` / `DownloadDirOpener` / `ShareClipboardWriter` / `ClipboardOversizeNotifier` / `FileTransferService` / `FileSharePortHolder` | 文件通道接入：系统分享与应用内「发送文件」共用同一条分流（`ShareDecision`）、待发送准备、事件转传输列表、前台服务与进度通知、完成后回写剪贴板；规则见 [`:core`](core/文件传输.md) |
| `feature/device/service` | `DeviceConnectionManager`(+ `Singleton`) / `AndroidDevicePortsProvider` / `AudioRelayController` / `AndroidOnlineDevicesCache` / `StateQueryResponder`；`system`：`SystemStateMonitor` / `LegacyDeviceMigrator`；`receiver`：`FairMemoryReceiver` / `RemoteNotificationClickReceiver` | 设备连接总控与安卓侧端口；单例经 `DeviceConnectionManagerSingleton` 按端口拆开取用（`getDeviceQuery` / `getDeviceAdmin` / `getDeviceMessage` / `getAudioRelay` 等） |
| `feature/media/audio` | `AudioRelayPlayer` / `AudioRelayForegroundService` | 音频转发播放与前台服务 |
| `feature/media/session` | `RemoteMediaSessionManager` / `MediaSessionResender` / `MediaSessionTimeoutCleaner` / `MediaControlUtil` / `LyricResolver` | 媒体会话监听与远程控制、超时清理与复传调度、歌词识别接线。`RemoteMediaSessionManager.sessions` 是分设备会话流的唯一拥有者；`MediaSessionTimeoutCleaner.host` 在首次收到媒体报文时惰性执行 `init()` 完成 `bind()` |
| `feature/media/sample` | `MediaSampleKey` / `PlaybackStatePosition` / `MediaStateApplier` | 采样去重键、播放位置推算接线与远端状态到展示模型的映射 |
| `feature/media/service` | `MediaSessionMonitorService` / `MediaProjectionForegroundService` / `MediaControllerRegistry` / `MediaSessionHealthMonitor` | 前台服务、媒体控制器注册表、会话健康检查与重试 |
| `feature/notification/service` | `NotifyRelayNotificationListenerService` / `ListenerForegroundController` / `MediaNotificationHandler` / `NotificationProcessedCache` / `HighPriorityNotifier` | 系统通知监听入口、前台通知与 WakeLock、媒体通知处理、已处理通知去重缓存、本地高优先级悬浮通知 |
| `feature/notification` | `NotificationRepository` / `NotificationPersistence` / `NotificationRecordStore` / `NotificationForwardRepository` / `NotificationHistoryPagingSource` / `NotificationCacheCleaner` / `NotificationTextReader` | 通知历史的持久化、分页、转发与缓存清理 |
| `feature/notification/filter` | `BackendLocalFilter` / `BackendRemoteFilter` / `RemoteFilterPendingMonitor` | 通知过滤判定与待撤回监控 |
| `feature/notification/superisland` | `SuperIslandConfigUtils` / `SuperIslandDisplayPipeline`；`cache` / `floating` / `formatter` / `media` / `notification` / `replica` / `store` | 超级岛三通道展示、配置、图片存储与复刻通知构建；`notification` 子包最大（13 文件） |
| `feature/scrcpy` | `ScrcpyFullscreenActivity` / `ScrcpyIconBitmap` / `ScrcpyShortcuts` | 全屏投屏活动与画中画、设备快捷方式、图标位图化；引擎在 `:scrcpy` |
| `ui/activity` | `MainActivity` / `GuideActivity` / `ShareIntakeActivity` / `ClipboardSyncActivity` / `DeveloperModeActivity` 及其协调器 | Activity 宿主与权限、捕获授权协调 |
| `ui/devtools` | `NotificationFieldDump*` / `NotificationDumpCache` | 通知字段转储页与导出缓存 |
| `ui/guide` | `GuideScreen` / `GuideBasicSettingsPage` / `GuideRequiredPermissionPage` / `GuideOptionalPermissionPage` / `GuideAppLogo` / `GuidePermissionUiState` | 引导页 |
| `ui/pages/about` | `UIAbout` / `SystemBars` | 关于页的安卓侧覆盖与系统栏外观 |
| `ui/pages/scrcpy` | `ScrcpyDeviceScreen` / `ScrcpyScreens` / `SettingsScrcpyScreen` | 屏幕镜像相关页面在安卓侧的接线 |
| `ui/pages/superisland` | `SuperIslandImageCache` | 超级岛历史图片缓存 |
