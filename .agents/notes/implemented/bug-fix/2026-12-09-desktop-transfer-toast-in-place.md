# Agent Note: 桌面传输通知原地更新进度

Status: implemented

## Problem

桌面端文件传输的每条 core 事件都会调用一次 `showTransferNotification`。winbridge 每次都构造一个新的 `ToastNotification`、设置同一个 tag 后 `Show`。WinRT 的语义是「同 tag 的新通知替换旧通知」：旧横幅先被收起，新横幅再弹出。进度事件按 100 ms 节流下发，于是传输期间横幅反复消失重现，看起来不是进度在推进，而是通知在被重发。

同一条链路上还有一处同源的重复提示：系统通知投递失败时，`DesktopNotificationPresenter` 回落到主窗口 Snackbar，回落判定没有区分「首次/终态」与「逐包进度」。系统通知不可用时（例如未打包运行），每条进度都会入队一条 3.5 秒的 Snackbar。

## Decision

**传输通知只在首次 `Show`，之后 `ToastNotifier.Update` 原地改绑定值。** winbridge 的传输通知改用数据绑定模板，标题、正文、进度值、进度文案四个字段都是 `NotificationData` 的键（`transferTitle` / `transferText` / `transferProgress` / `transferLabel`）。首次调用把数据随 `ToastNotification.SetData` 一起交给 `Show`，随后补一次 `Update` 兜底；此后每次更新只调 `UpdateWithTag`。

**只有 `Update` 失败才重建。** `NotificationNotFound`（用户清除、过期）与 `Failed`（绑定不成立）都会退化为「Show 一次带绑定模板的通知 + 补一次 Update」，保证进度不会停住；正常路径不重建横幅。

**不确定进度是同一个模板里的取值。** 待确认状态把 `transferProgress` 写成 `indeterminate`，因此「等待确认 → 传输中」也不必重建通知。

**Show/Update 串行化。** 事件来自不同的协程，并发的首次调用会各自 `Show`，留下两条同 tag 通知；winbridge 用互斥锁把整段投递串起来，并用单调递增的 `NotificationData.SequenceNumber` 让系统丢弃乱序更新。

**Snackbar 回落只在状态切换。** `publishTransfer` 增加 `fallback` 参数，`DesktopFileSharePort` 仅在条目状态不是 `RUNNING`（待确认、完成、失败）时允许回落，逐包进度只更新通知与卡片。

## Alternatives considered

**继续 Show 同 tag，调低更新频率。** 频率只决定闪烁多频繁，不改变「每条更新都重建通知」这一事实；传输一小时的文件仍会持续闪烁。

**只在开始与结束各发一条通知。** 通知中心里看不到进度，与安卓同口径的行为退化为「传输中」静态文案。

**只更新叠加层通知卡片。** 卡片只在叠加层展开时可见；系统通知中心仍需要进度条，且它才是桌面端后台场景的可见通道。

**改用 Windows App SDK 的 `AppNotificationManager`。** 同样以 tag 表达替换，没有原地更新接口；新依赖带来与 MSIX 打包、AUMID 注册的另一套约束，收益与现有 WinRT 路径相同。

**在 Kotlin 侧记录已发出的通知状态并跳过重复事件。** 状态在进程内且与 WinRT 通知是否仍存在不同步；用户清除通知后无法恢复，仍需要一次 Show。判定放在持有 WinRT 对象的 winbridge 内更直接。

## Consequences

同一笔传输从头到尾只有一条系统通知，进度条推进不再伴随横幅收起与弹出；状态文案（等待确认、传输中、完成、失败）也通过绑定更新。

通知被用户清除或过期后，下一条事件会重新 `Show`，因此通知中心里可能再次出现该传输——这是恢复可见性的代价，与安卓对同一 id 重新 `notify` 的行为一致。

数据绑定要求四个键每次更新都齐全；缺键会显示占位符，因此 `Update` 的数据构造函数集中在一处，不按调用方挑选字段。

Snackbar 回落只覆盖状态切换，系统通知长期不可用时传输中的字节进度只出现在传输列表与通知卡片里。

## Testing

`cargo check --offline` 与 `cargo clippy --offline --all-targets` 覆盖 winbridge 的编译与静态检查。

`:desktop:compileKotlinJvm` 覆盖新参数在桌面端的绑定与调用点。

`:desktop:jvmTest` 的 `DesktopFileTransferNotificationTest` 锁定回落规则：只有状态切换回落 Snackbar，逐包进度不回落。

通知横幅的实际行为需要打包运行（未打包进程没有应用标识，CreateToastNotifier 会失败并走 Snackbar 回落），因此以设备上执行一次文件传输确认进度条原地推进为准。
