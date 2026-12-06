# `:app` — 关键类速查

本页只列 `:app` 自身的文件与类。页面、组件与 ViewModel 在 [`:shared`](shared.md)，领域模型与端口契约在 [`:domain`](domain.md)，设备状态存储与回调分发在 [`:core`](core.md) 的 `device/`。

| 包 | 类 | 职责 |
|---|---|---|
| 根 | `NotifyRelayApplication` | 应用入口：初始化数据层、注册各端口与单例 |
| `util` | `ApkArchMatcher` / `LogDirectoryOpener` | 依据设备 ABI 匹配更新包；打开日志目录 |
| `port` | 按域分子包存放 `Android*Port`（`clipboard` / `file` / `scrcpy` / `notification` / `superisland` / `media` / `appslist` / `device`）；包根留组装入口 `AndroidUiPorts` / `AndroidPlatformPorts` / `ProvideGuideResources` / `ProvidePairingDependencies` | `:domain` 与 `:shared` 端口契约的安卓实现集中处；特性包只保留自身逻辑与接线 |
| `provider` | `LogDocumentsProvider` | 经 `DocumentsProvider` 导出日志分片 |
| `sync` | `ConnectionDiscoveryManager` / `ConnectionKeepAlive` / `HeartbeatProcessor` / `MessageSender` | 局域网发现、保活与重连、心跳、消息发送（`MessageSender` 为门面，`SendGateway` 与 `builder/*` 为具体实现） |
| `sync/builder` | `ChatMessageBuilder` / `MediaMessageBuilder` / `SuperIslandMessageBuilder` | 三类报文的构造；协议封装的 `ProtocolSender` 在 [`:core`](core.md) 的 `device/` |
| `sync/notification` | `NotificationProcessor` / `StatusProcessor` / `SuperIslandProcessor`；`data` 子包的 `NotificationAction` / `NotificationRecord` | 三类协议的处理与报文模型 |
| `feature/appslist` | `InstalledAppsRepository` / `AppIconRepository` / `RemoteAppsCache`；`launch`：`AppLaunchManager`；`sync`：`AppListSyncManager` / `IconSyncManager` | 应用列表采集与枚举、图标缓存、跨端同步与远程拉起（枚举与标签获取工具在 `:base` 的 `AppListHelper`；置顶在 `:data`） |
| `feature/clipboard` | `ClipboardSyncManager` / `ClipboardProcessor` / `ClipboardSyncReceiver` / `ClipboardSyncSwitch` / `FcitxClipboardManager` / `FcitxClipboardReceiver` | 剪贴板同步（含 Fcitx 适配）：监听即 Fcitx5 的剪贴板广播（仅条目文本非空时广播），另一条取剪贴板路径是通知点按经透明 Activity；写回文本按原样、图片写成内容 URI，超过 2 MiB 转文件通道。判定在 [`:core`](core.md) |
| `feature/share` | `ShareIntakeParser` / `ShareIntakeRouter` / `ShareDecision` / `ClipboardOversizeGuard` / `DownloadDirResolver` / `DownloadDirOpener` / `ShareClipboardWriter` / `ClipboardOversizeNotifier` / `FileTransferService` / `FileSharePortHolder` | 文件通道接入：系统分享与应用内「发送文件」共用同一条分流（`ShareDecision`）、待发送准备、事件转传输列表、前台服务与进度通知、完成后回写剪贴板；规则见 [`:core`](core/文件传输.md) |
| `feature/device` | `DeviceConnectionManager`(+ `Singleton`) / `AndroidDevicePortsProvider`；`audio`：`AudioRelayController`；`state`：`AndroidOnlineDevicesCache`；`statequery`：`StateQueryResponder`；`system`：`SystemStateMonitor` / `LegacyDeviceMigrator`；`receiver`：`FairMemoryReceiver` / `RemoteNotificationClickReceiver` | 设备连接总控与安卓侧端口；单例经 `DeviceConnectionManagerSingleton` 按端口拆开取用（`getDeviceQuery` / `getDeviceAdmin` / `getDeviceMessage` / `getAudioRelay` 等） |
| `feature/media/audio` | `AudioRelayPlayer` / `AudioRelayForegroundService` | 音频转发播放与前台服务 |
| `feature/media/session` | `RemoteMediaSessionManager` / `MediaSessionResender` / `MediaSessionTimeoutCleaner` / `MediaControlUtil` | 媒体会话监听与远程控制、超时清理与复传调度。`RemoteMediaSessionManager.sessions` 是分设备会话流的唯一拥有者；`MediaSessionTimeoutCleaner.host` 在首次收到媒体报文时惰性执行 `init()` 完成 `bind()` |
| `feature/media/sample` | `MediaSampleKey` / `PlaybackStatePosition` / `MediaStateApplier` | 采样去重键、播放位置推算接线与远端状态到展示模型的映射 |
| `feature/media/lyric` | `LyricResolver` | 歌词识别的安卓接线：取 `MediaController` 元数据、按稳态复核调度，识别本身在 `:domain` 的 `SongRecognizer` |
| `feature/media/service` | `MediaSessionMonitorService` / `MediaProjectionForegroundService` / `MediaControllerRegistry` / `MediaSessionHealthMonitor` | 前台服务、媒体控制器注册表、会话健康检查与重试 |
| `feature/notification/service` | `NotifyRelayNotificationListenerService` / `ListenerForegroundController` / `MediaNotificationHandler` / `NotificationProcessedCache` | 系统通知监听入口、前台通知与 WakeLock、媒体通知处理、已处理通知去重缓存 |
| `feature/notification` | `HighPriorityNotifier` | 本地高优先级悬浮通知，5 秒后自动取消 |
| `feature/notification/filter` | `BackendLocalFilter` / `BackendRemoteFilter`（门面）/ `RemoteFilterPendingMonitor` | 通知过滤的平台侧取数（`StatusBarNotification` 字段、常驻与重要性标志）与待撤回监控。转发判定、占位队列与标题归一在 Rust core，经 `LocalForwardPort` 与 `NativeCore.placeholder*` 调用；已入库检定不在本包，见 `:core` 的 `InboundNotificationProcessor.isDuplicate` |
| `feature/notification/superisland/config` | `SuperIslandConfigUtils` | 岛开关、展示通道与注入方式的读取；`needClickIntent` 的唯一判定处 |
| `feature/notification/superisland/formatter` | `SuperIslandDataFormatter` / `SuperIslandStructuredDataHelper` / `SuperIslandAppIconFallback` | 远端载荷到展示结构的整理：ParamV2 解析、结构化字段透传与图标补全（[口径](../机制/超级岛.md#app-icon-fallback)） |
| `feature/notification/superisland/cache` | `SuperIslandBitmapCaches` / `SuperIslandImageStore` | 位图与图片存储；`SuperIslandBitmapCaches.clearAll()` 是统一回收入口 |
| `feature/notification/superisland/floating` | `FloatingWindowManager` / `FloatingWindowContainer` / `FloatingComposeContainer` / `FloatingWindowLifecycleOwner` | 悬浮窗管理与 Compose 渲染（`FloatingWindowLifecycleOwner` 为两套 LifecycleOwner 的唯一实现） |
| `feature/notification/superisland/media` | `MediaCapsulePresenter` / `LyricsSplitter` | 媒体胶囊展示与歌词拆分（拆分逻辑单一来源）；息屏字段 `aodTitle` / `aodPic` 在此构建，`aodPic` 复用封面资源 key |
| `feature/notification/superisland/notification` | `NotificationGenerator`（编排门面）/ `MediaReplicaNotifier` / `GeneralReplicaNotifier` / `ReplicaIconCache` / `ReplicaScrollUpdater` / `ReplicaSmallIconInjector` / `LiveUpdatesNotificationManager` / `LiveUpdatesProgressStyleBuilder` / `LiveUpdatesIconLoader` / `NotificationIntentFactory` / `NotificationBroadcastReceiver` / `BitmapTextMeasurer` / `ReplicaContent` | 实况通知生成与点击、关闭广播入口；`LiveUpdatesNotificationManager.dismiss(sourceId, ctx?)` 为 Live Updates 撤回唯一入口 |
| `feature/notification/superisland/pipeline` | `SuperIslandDisplayPipeline` + `DisplayRequest` / `DisplayContent` / `Channel` | 三通道（浮窗 / 列表 / 通知）共享的「展示一跳」：版本与竞态双守卫、标题回退、注入模式迁移、指纹与跳过刷新、LU 与复刻二路发送 |
| `feature/notification/superisland/replica` | `FloatingReplicaManager`（展示与关闭的统一门面）/ `FloatingReplicaWindowManager`（纯 overlay 宿主）/ `FloatingReplicaNotificationManager` / `FloatingReplicaListModeManager` / `ReplicaDisplayContent` / `ReplicaTtlRegistry` / `ReplicaNotificationCloser` / `ReplicaDisplayCache` | 悬浮岛镜像副本（多窗口与列表模式）；状态与副作用分离 |
| `feature/notification/superisland/store` | `SuperIslandSourceStore` / `LocalSuperIslandTracker` | 按 sourceId 聚合的岛状态单一来源：远端载荷与本地生命周期（entryKey 集合、通知 id、版本号、内容指纹、注入模式、超时任务、隐藏条目）同处一个对象；`clear()` 只清远端载荷，`clearAllMappings()` 清本地生命周期 |
| `feature/scrcpy` | `ScrcpyFullscreenActivity` / `ScrcpyShortcuts` / `ScrcpyIconBitmap` | 屏幕镜像的全屏活动与画中画、设备快捷方式、图标位图化；端口实现在 `port`，引擎在 `:scrcpy` |
| `notification` | `NotificationRecordStore`（Room 持久化单例）/ `NotificationRepository`（内存态、去重与同步；历史页增删不经它）/ `NotificationTextReader` / `NotificationCacheCleaner` / `NotificationPersistence` / `NotificationHistoryPagingSource` / `NotificationForwardRepository` | 通知记录的持久化、读取与历史分页；历史页的增删由历史端口落库后推送信号，分页源直接读库 |
| `ui/activity` | `MainActivity`(+ `MainActivityContent` / `MainActivityPermissions` / `ScreenCaptureCoordinator` / `SuperIslandTestLauncher`) / `GuideActivity` / `DeveloperModeActivity` / `ClipboardSyncActivity` / `ShareIntakeActivity` | Activity 与主界面组件 |
| `ui/guide` | `GuideScreen` / `GuideBasicSettingsPage` / `GuideRequiredPermissionPage` / `GuideOptionalPermissionPage` / `GuidePermissionUiState` / `GuideAppLogo` | 安卓侧引导页（欢迎、协议与完成页在 `:shared` 的 `ui/guide`） |
| `ui/devtools` | `NotificationFieldDumpPage` / `NotificationFieldDumpViewModel` / `NotificationFieldDump` / `NotificationDumpCache` | 通知字段转储页（开发者选项入口）：经反射抓取当前活跃通知的全部字段，卡片外显包名、长按选择复制或分享 JSON；字段数据仅内存留存，导出文件集中在 `externalCacheDir/notification_dump/` 并可一键清理 |
| `ui/screen` | `ScrcpyDeviceScreen` / `ScrcpyScreens` / `SettingsScrcpyScreen` | 屏幕镜像相关页面在安卓侧的接线 |
| `ui/pages` | `UIAbout` / `superisland/SuperIslandImageCache` | 关于页的安卓侧覆盖与超级岛历史图片缓存 |
| `ui/common` | `SystemBars`（`SetupSystemBars`） | 状态栏与导航栏图标的明暗设置；通用页面组件位于 `:shared` 的 `notifyrelay.shared.ui.common` 下的 `layout` / `preference` / `glass` / `filetype` / `theme` / `format` / `runtime` 子包 |
