# Agent Note: 上帝类治理的职责归属

Status: implemented

## Problem

`GOD_CLASSES.md` 粗检出 18 个多职责类型与 7 个边界候选。类型同时承担协议、状态、持久化与生命周期时，单点修改需要重新理解整条链路；直接沿用原类型名把全部逻辑搬入新文件，则只是改变文件名而没有职责归属。

## Decision

职责移到实际协作的下层或专用类型；原类型仅在承担真实状态或编排时保留，纯转发门面删除并由调用方直连真实协作者。没有自然接收方的职责拆为同包新文件。迁移以行为等价为边界：公共入口、SQL 与 JSON 格式、日志 TAG、并发容器、时序与失败语义保持不变。

- 桌面端：`NamedPipeSceneServer` 的会话状态、帧写出与安全描述符分别由 `ScenePipeState`、`ScenePipeWriter`、`ScenePipeSecurity` 承担，握手、订阅、心跳与关闭仍在原类；`DesktopMediaControlPort` 只保留接口实现与接收模式，会话表、轮询与上报由 `DesktopMediaSessionStore`、`DesktopLocalMediaSessionPoller`、`DesktopMediaStateReporter` 承担，控制动作复用 `DesktopMediaKeySender`；`DesktopScrcpyLauncher` 只保留启动与按设备停止编排，路径、进程登记、解锁归 `DesktopScrcpyToolPaths`、`DesktopScrcpyProcessRegistry`、`DesktopScrcpyUnlocker`；`DesktopAdbService` 只保留生命周期与轮询，状态监听归 `DesktopAdbStatusTracker`，自动连接与 IP 提供者归 `DesktopAdbAutoConnector`。
- 数据层：`DatabaseRepository` 只保留单例注入与九个 DAO、四个编排仓储的暴露，不再有数据访问转发方法；单表读写直连 DAO，跨表编排归 `NotificationRecordRepository`（留存裁剪）、`SuperIslandHistoryRepository`（图片装配、去重、替换/删除回收）、`DeviceMigrationRepository`（临时表）、`AppRepository`（联合写入与重建）；`MirrorFilterRepository` 已删除，镜像过滤直连 `SuperIslandMirrorFilterDao`；`RemoteFilterRepository` 的 Rust 配置编码与持久化映射归 `RemoteFilterConfigCodec`、`RemoteFilterPersistence`。
- 通知与超级岛：`NotifyRelayNotificationListenerService` 只保留系统回调与媒体静态接线，通知流水线归 `NotificationListenerProcessor`，媒体处理由 `MediaNotificationHandler` 承担；`LiveUpdatesNotificationManager` 持有渠道与发布生命周期，策略、文本与通知构建归独立协作者；图标写入、位图加载与胶囊通知构建归 `ReplicaSmallIconWriter`、`ReplicaIconBitmapLoader`、`ReplicaCapsuleNotificationBuilder`；`SuperIslandStructuredPayloads`、`SuperIslandLocalNotificationInjector`、`SuperIslandStructuredPictures` 承担载荷、注入与图片；`SuperIslandProcessor`、`SuperIslandSourceStore`、`FloatingWindowManager` 分别保留入站编排、远端载荷、条目状态机，去重/过滤/合并、映射/状态/超时/隐藏条目、条目存储/调度拆为同包协作者，状态持有者直接暴露其并发容器，不再为容器操作提供同名转发方法；`FloatingReplicaOverlayController` 持有唯一 `FloatingWindowManager` 并编排浮窗展示与切换。
- 剪贴板、媒体与发现：`ClipboardContentIo`、`ClipboardSender` 持有作用域并承接入站与直发编排，`ClipboardImageStore` 管理图片临时文件，`FcitxPairingClient` 与 `FcitxClipboardCrypto` 承担配对与加解密；`RemoteMediaSessionStore`、`RemoteMediaInboundParser`、`RemoteMediaReceivePolicy`、`RemoteMediaControlSender` 分别承担会话、解析、接收策略与控制发送；`AudioRelayPlayer` 只保留会话启停编排，播放与采集循环归 `AudioRelayPlayback`、`AudioRelayCapture`；`ConnectionDiscoveryManager` 删除，网络回调、组播锁与发现策略并入 `DeviceConnectionManager` 持有的 `LanDiscoveryStrategy`，电量签名复用 `SystemStateMonitor.signedBatteryLevel`。
- 边界候选：`NativeCore` 保持为 UniFFI 门面，转发绑定调用与失败值；`AppDatabaseMigrations` 保持为迁移定义集合；`PairingCallbackHandler` 保持为回调协议分派器；`NotificationFieldDump` 拆出文本渲染器 `NotificationFieldDumpText`；`BitmapUtils` 删除，`BitmapPool` 持有缓存与画布清理，`TextBitmapRenderer`、`ProgressBitmapRenderer` 直接使用缓存池；`OverlaySceneBridge` 拆出像素哈希与帧率日志；`AudioRelayPlayer` 拆出播放与采集。

## Alternatives considered

**为每个类型建立继承子类。** 这些类型大多为 `object` 或 `final class`，没有可承接职责的业务子类；为拆分而造子类只会把组合关系伪装成继承，并让调用方依赖具体子类型。

**只移动文件而不改变类型职责。** 原类型仍持有全部方法与状态，行数下降只来自物理移动，后续修改仍要穿过同一类型。

**把状态或轮询并入不相关的既有服务。** 例如并入 `DesktopAudioRelayPort` 或系统媒体中心会让音频中继反向依赖轮询与会话表，形成职责混杂。

## Consequences

`DatabaseRepository` 只保留单例注入与九个 DAO、四个真实编排仓储的暴露，不再提供数据访问转发方法；`ClipboardSyncManager`、`FcitxClipboardManager`、`RemoteMediaSessionManager`、`SuperIslandStructuredDataHelper`、`ReplicaSmallIconInjector`、`FloatingReplicaWindowManager`、`BitmapUtils` 与 `ConnectionDiscoveryManager` 已删除，调用方直连真实协作者；`DesktopScrcpyLauncher`、`DesktopAdbService`、`DesktopMediaControlPort`、`LiveUpdatesNotificationManager`、`AudioRelayPlayer` 只保留有自身编排逻辑的方法。新增协作者大多为 `internal` 或同包实现类，`RemoteMediaControlSender` 成为 `AndroidMediaControlPort` 的直接依赖。现有单元测试覆盖结构化数据、数据库、桌面协议与端口，浮窗、通知服务、剪贴板、音频与发现路径依赖 Android 运行时或原生桥，行为等价性依赖编译、现有单测与逐段搬移核对。

## Testing

相关改动以 `:app:compileDebugKotlin`、`:app:testDebugUnitTest`、`:data:jvmTest`、`:desktop:compileKotlinJvm`、`:desktop:jvmTest`、`:superislandui:allTests`、`:core:compileKotlinJvm` 与 ktlint 验证；仓库门禁 `pnpm run test:docs`、`pnpm run verify-duplication`、`pnpm run verify-package-layering` 通过。