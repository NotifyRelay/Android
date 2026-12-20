# 上帝类行数粗检记录

本文记录 2026-12-16 对 NotifyRelay Android 自研 Kotlin 源码的一次性只读粗检结果，不参与文档门禁（`scripts/doc-system.config.ts` 的 `markdownPatterns` 不覆盖根目录的非 README 文档）。

## 检测口径

- 语料：`app`、`base`、`core`、`data`、`desktop`、`domain`、`overlay-api`、`shared`、`superislandui` 九个自研模块的 `.kt` 文件；排除 `scrcpy`、`checkupdata` 两个 git 子模块及 `build`、`.gradle`、`.idea`、`.kotlin` 目录。
- 统计单位：顶层 `class` / `object` 类型体，从类型声明到配对右花括号；行数为代码行，排除空行、注释与字符串字面量内容。
- 阈值：类型体代码行 ≥ 200 且至少含一个方法，作为上帝类观察线；≥ 300 为优先治理线。纯数据类（`data class`）、枚举、密封接口与无方法的常量/样例对象不计入。
- 判读：行数只作初筛。确认上帝类需要类型内存在多个可命名的职责；行数由绑定转发、迁移步骤、反射遍历、音频缓冲或单条录制流水线等结构性原因造成的，列为边界候选。

## 确认的上帝类（多职责）

| 类型体代码行 | 类型 | 名称 | 方法数 | 模块 | 多职责证据 |
|---:|---|---|---:|---|---|
| 471 | class | `NamedPipeSceneServer` | 21 | desktop | 管道生命周期、握手与订阅协议、帧写出、安全描述符构造同处一类 |
| 422 | object | `SuperIslandStructuredDataHelper` | 14 | app | 结构化数据注入、位图编解码与压缩、动作 Bundle 注入、焦点动作注册 |
| 405 | class | `NotifyRelayNotificationListenerService` | 27 | app | 系统服务回调、媒体会话、转发、历史落库、前台通知、WakeLock |
| 399 | class | `DatabaseRepository` | 75 | data | 75 个方法横跨配置、通知、超级岛历史、图片、镜像过滤、黑白名单、包名组、应用与关联八类数据 |
| 336 | object | `DesktopScrcpyLauncher` | 24 | desktop | 工具路径解析与缓存、进程启动、按序列号登记、密码缓存与解锁、窗口图标 |
| 314 | object | `SuperIslandProcessor` | 8 | app | 单个 `process` 方法约 320 行，内联去重、过滤、字段合并、验证码替换 |
| 299 | object | `ClipboardSyncManager` | 11 | app | 文本与图片双通道读写、图片临时文件与清理、发送与结果回写 |
| 299 | object | `LiveUpdatesNotificationManager` | 12 | app | 渠道创建、资格判定、初始与基础通知构建、发布、HTML 文本处理、结构化数据 |
| 294 | object | `RemoteMediaSessionManager` | 19 | app | 接收模式与开关、会话状态机、媒体报文解析、本机控制指令 |
| 285 | class | `RemoteFilterRepository` | 16 | data | 过滤模式、去重、包名组、黑白名单状态、持久化与 Rust 配置 JSON 序列化 |
| 279 | object | `ReplicaSmallIconInjector` | 11 | app | 小图标注入、远程与相册位图下载、缓存、胶囊通知重建 |
| 262 | object | `FloatingReplicaWindowManager` | 10 | app | 浮窗权限、窗口添加与移除、条目增删与点击、生命周期 |
| 262 | object | `SuperIslandSourceStore` | 41 | app | 载荷合并，41 个方法覆盖映射、通知 id、指纹、版本、注入模式、超时任务与隐藏条目 |
| 239 | class | `FloatingWindowManager` | 12 | app | 条目状态机、折叠与移除调度、高度更新、列表排序、回调 |
| 229 | class | `DesktopMediaControlPort` | 18 | desktop | 本机会话轮询、媒体键注入、状态上报、接收模式、远端会话表 |
| 215 | object | `FcitxClipboardManager` | 10 | app | 服务绑定、配对请求、解绑、Keystore 加解密 |
| 206 | object | `DesktopAdbService` | 18 | desktop | 设备轮询、添加与移除事件、自动连接、状态发布、监听器 |
| 200 | class | `ConnectionDiscoveryManager` | 12 | app | 网络回调、组播锁、局域网与直连发现策略、电量签名、心跳模式切换 |

## 边界候选（行数来自结构性原因）

| 类型体代码行 | 类型 | 名称 | 方法数 | 模块 | 行数来源 |
|---:|---|---|---:|---|---|
| 520 | object | `AppDatabaseMigrations` | 26 | data | 16 个版本迁移定义与迁移辅助函数 |
| 501 | object | `NotificationFieldDump` | 24 | app | 反射转储工具，方法为同一转储流程的细分步骤 |
| 498 | object | `NativeCore` | 87 | core | Rust 核心门面，逐一转发 UniFFI 绑定 |
| 259 | object | `BitmapUtils` | 7 | superislandui | 文本与进度位图渲染、颜色解析、LRU 缓存 |
| 217 | class | `AudioRelayPlayer` | 4 | app | 音频缓冲与采集/播放循环 |
| 202 | class | `PairingCallbackHandler` | 7 | core | 握手、配对、接受、拒绝与心跳回调 |
| 201 | class | `OverlaySceneBridge` | 11 | desktop | 录制循环、帧率统计、像素哈希、内容测量，单一推流职责 |

## 已剔除的误报

- 初版扫描器把无花括号的 `data class` 声明后的下一个类型体算入前者，导致 `DesktopDeviceManager`（实约 190 行）、`MirrorDevice`（纯数据类）、`SuperIslandHistoryEntryUi`（私有数据类）行数虚高；修正括号匹配后剔除。
- `ParamV2`（236 行）、`FileTypeTables`（276 行）、`PreviewData`（212 行）为纯数据模型或常量/样例对象，无方法，按口径不属于上帝类。

## 复现

行数取 `git` 跟踪的自研 `.kt` 文件，按顶层类型配对花括号统计非注释、非空行；类型体代码行 ≥ 200 且含 `fun` 即进入复核。本文只记录结论，不提供自动化门禁。
