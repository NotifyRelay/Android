# Agent Note: 桌面端原生能力按归属分给 WinBridge 与平台侧

Status: implemented

## Problem

桌面端有 13 处用 JNA 直接调 Win32，各自封装一份 Win32 声明：电源状态（`GetSystemPowerStatus`、`PowerSettingRegisterNotification`）、会话锁屏（`OpenInputDesktop`）、媒体键注入（`keybd_event`）、键盘钩子（`SetWindowsHookExW` 与消息泵）。这些声明里含跨语言结构布局——`SYSTEM_POWER_STATUS`、`GUID`、`DEVICE_NOTIFY_SUBSCRIBE_PARAMETERS`、`HOOKPROC`——手工维护时两侧漂移不报错：字段顺序错位会静默读到错值，回调签名错位会在运行时崩溃。

手写 JNA 还带来一处行为问题：键盘钩子的回调运行在系统投递输入的线程上，原实现（`KeyboardHookBridge`）在回调内更新状态、判定映射、投递提示。平台侧任一环节卡顿——映射规则要从 `Storage` 反序列化，提示要跨到协程——都会连带整个系统的键盘输入变慢。这与该能力「仅查看」的语义不符。

## Decision

原生能力按归属分给两侧：与 JVM 进程自身状态无关的进 WinBridge，依赖 JVM 窗口与组合树的留在平台侧。

本次迁入 WinBridge 的是电源状态、会话锁屏、媒体控制下发与键盘监听四类。Rust 侧新增 `power.rs`、`session.rs`、`media_control.rs`、`keyboard.rs`，导出面在 `src/api/mod.rs`：`power_status`、`start_power_watch`、`stop_power_watch`、`is_session_locked`、`send_media_control`、`start_keyboard_hook`、`stop_keyboard_hook`、`is_key_toggled`、`is_key_async_down`，回调接口为 `PowerStatusSink` 与 `KeyEventSink`，枚举为 `MediaKey`。平台侧单点入口仍是 `platform/WinBridgeNative.kt`。

键盘监听经 `keytap` 实现，不由本库手写钩子。键标识是物理键位名（`A`、`Digit1`、`ShiftLeft`），与键盘布局无关；未识别的键以 `unknown:<码>` 形式给出。事件自 `keytap` 的通道读出后经队列转入独立交付线程，平台回调在交付线程上进行。

输入路径不阻塞靠两层保证：事件回调只把事件写入队列，事件在原生侧的独立交付线程上送达平台侧；队列满时丢弃最旧事件而非阻塞写入。电源状态监听同理，系统回调只置位信号，状态读取与平台回调在交付线程上进行。媒体控制下发优先对当前 SMTC 会话调用其控制接口，会话不存在或不支持时回退为注入系统媒体键。

两处监听的骨架相同——运行标志、全局槽、平台接收者——集中在 `watch.rs`，领域逻辑留在各自模块。钩子回调只读队列槽，与停止流程争用的全局槽分开：回调运行在系统输入路径上，不与停止流程抢同一把锁。

留在平台侧的是剪贴板变更监听与剪贴板写入：前者子类化主窗口的窗口过程并把非 `WM_CLIPBOARDUPDATE` 消息交回原过程，窗口过程链的所有权在 JVM 窗口；后者与前者同属一条剪贴板通道，LF 归一是跨端协议口径而非原生能力，与 Rust 侧分离会让口径与写入分属两处。矢量场景管道与像素写出同样留在平台侧：协议由本仓与 Gamebar 小组件共同定义，且帧像素来自 Skia 原生地址，当前是零拷贝直写管道，搬到 Rust 需要每帧跨 FFI 拷贝数 MB。

原 `platform/BatteryLevel.kt` 与 `platform/PowerStatusMonitor.kt` 合并为后者：读数与监听都来自同一原生能力，职责不再分属两处。

## Alternatives considered

**把剩余的 JNA 声明一并迁入 WinBridge。** 剪贴板监听的窗口过程子类化需要 JVM 窗口句柄与原过程指针的跨 FFI 交接，交接本身要处理回调期间窗口销毁与原过程失效两类时序，复杂度高于它消除的漂移风险。文件对话框（`IFileOpenDialog`）确实适合迁移——现实现手写 9 个 COM 虚表下标常量与 GUID 拼装，下标漂移不报错——但它与本次四项能力不构成同一批决策，单独迁移更清晰。

**让键盘钩子继续留在平台侧，只把钩子安装下沉。** 半程方案下事件仍要跨一次 FFI 回到平台线程，平台侧卡顿仍会拖慢交付；且回调签名与 `KBDLLHOOKSTRUCT` 布局仍要手工维护，漂移风险没有消除。

**在本库手写低级键盘钩子。** 首版按此实现：钩子过程在本库内，`SetWindowsHookExW` 的模块句柄传主模块。系统按模块句柄在模块的导出表里找钩子过程地址，主模块里没有该符号，于是钩子安装成功而回调永不触发——安装日志正常，按键状态恒为空。

**改用 `raw-input`。** 它的键标识正是 Win32 虚拟键码，输出格式合适；但其 Windows 实现同样走低级钩子并传主模块句柄，在本库作为 cdylib 时同样不触发。

**改用 `keytap`。** 它的钩子过程在 `SetWindowsHookExW` 的模块句柄上取 NULL——全局低级钩子不使用该句柄，故装在 cdylib 里也能触发。它的输出是物理键位名而非虚拟键码，故平台侧的键标识一并改为物理键位，映射规则的持久化格式随之从整型改为字符串。

**在 Rust 侧直接调用目标应用的播放控制而不经 SMTC 会话。** 会话对象是系统媒体中心的公开入口，控制能力随应用实现而异，无会话时无路可走。回退到媒体键注入覆盖了这类情形。

## Consequences

键盘事件的传递多一跳跨语言调用。队列容量 256 条，满时丢弃最旧事件：宁可丢状态也不拖慢输入路径。

新增依赖 `keytap`（`0.4`）：其 `windows-sys` 依赖与本库的 `windows` 0.58 无冲突。

键标识从虚拟键码改为物理键位名后，映射规则的持久化格式从整型数组变为字符串数组；旧记录解码失败，按既有约定回落为空列表。切换键的锁定状态与全局异步按下状态仍取自 Win32（`GetKeyState` / `GetAsyncKeyState`），故只对三个切换键与修饰键有意义，其余键查询恒为 false。

媒体控制下发的语义变了：优先走会话控制接口，被控制的应用可能与读到会话的应用不同（系统媒体中心对全部会话可见，而 `GetCurrentSession` 只给当前会话）。回退路径的媒体键注入保持原行为。

电源状态读数与监听的失败都折算为「本轮无数据」：库不可用时读数回落 100／未充电，与 Windows 端各分支的默认值一致。

`windows` crate 需新增 feature：`Win32_System_Power`、`Win32_System_SystemServices`、`Win32_System_StationsAndDesktops`、`Win32_UI_WindowsAndMessaging`、`Win32_UI_Input_KeyboardAndMouse`、`Win32_System_LibraryLoader`、`Win32_System_Threading`。版本仍锁 `0.58`，该版本已含全部所需符号。

绑定生成物带入 2 条模板自有的 `Expression is unused` 警告，与电池库同一基线。

首版实现有三处只在运行时暴露的缺陷：队列槽从未被写入，事件永不入队；模块句柄传主模块导致钩子回调不触发；换用 `raw-input` 后其钩子同样传主模块句柄，在 cdylib 里仍不触发。三者都不产生编译错误与安装错误。故 `keyboard.rs` 内置端到端测试：合成一次按键并断言事件到达接收者、键标识为物理键位名；另有队列顺序与载荷、队列满时丢弃最旧的测试。
