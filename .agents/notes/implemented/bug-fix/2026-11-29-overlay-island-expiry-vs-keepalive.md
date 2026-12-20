# Agent Note: 叠加层超级岛存活判据与保活语义互斥

Status: implemented

## Problem

PC 叠加层上的超级岛会周期性消失，并在重新出现时展开 3 秒。消失与展开成对出现，间隔约等于非媒体展示时限加一个保活周期。

根因是展示侧把「存活」定义成「内容多久没变」，而对端把保活重发的同一份内容当成正常心跳：

- `ReplicaExpiry.isExpired` 只看内容变化时刻，而保活包按定义不改内容。`state_merge` 的保活路径发 `diff_island(&last_val, &last_val)`，字段逐项与基线相同。
- `DesktopOverlayStore.putSuperIsland` 在内容相同时保留原有 `updatedAt`，于是保活再密也不推迟回收。非媒体条目在首次展示后 12 秒必被 `pruneSuperIslands` 摘掉。
- 摘掉时 `removeSuperIsland` 同时 `release` 展开状态；下一次保活重建条目，展开状态机是全新的，`tick` 把 `expandedFor != contentKey` 判为新内容，无条件展开 3 秒。

结果是「来源持续存活 ⇒ 回收条件恒为真」，只能靠反复重建维持展示，每次重建必然带一次展开。[2026-11-18 的修复](2026-11-18-overlay-superisland-and-notification-never-expire.md)把 `updatedAt` 改成内容变化时刻，解决了「永不消失」，但同时让保活失去续命能力。

## Decision

**条目持有两条时刻，分别表达两件事。**

- `SuperIslandEntry.receivedAt`：每次报文到达刷新，表达「来源仍然存在」，是 `ReplicaExpiry` 的唯一判据。
- `SuperIslandEntry.updatedAt`：标题、正文、`paramV2` 或图片真正变化时刷新，表达「内容何时变化」，决定是否重新展开，并作为远端计时器换算到本地时钟的基准。

`putSuperIsland` 在内容相同时用 `previous.copy(receivedAt = entry.receivedAt)`，保留内容时刻、推进到达时刻。`SuperIslandEntry.hasSameContent` 两条时刻都不比较。

`ReplicaExpiry.isExpired` / `remainingMs` 的入参由 `updatedAtMs` 改为 `lastSeenAtMs`，语义即「最近一次收到该来源报文」；`pruneSuperIslands` 与 `nextSuperIslandExpiryInMs` 传 `receivedAt`。Android 侧同口径，`FloatingWindowManager` 本来就按到达重新排移除任务。

## Alternatives considered

**把保活包排除在「到达」之外，仍按内容判定。** 这正是本次要修的形态：保活包的内容等价性使其无法证明存活，条目只能等下一次内容变化。

**让对端不再为无变化的会话发保活。** 保活是链路抖动自愈的唯一手段，去掉后丢一次变更就永久缺内容。

**把 `NON_MEDIA_VIEW_TTL_MS` 拉长以覆盖多次保活。** 只改变症状周期，不改变「回收条件恒为真」；只要保活周期短于时限，条目仍会在内容不变时被摘掉再重建。它也没有解决「内容变化即重新展开」与重建展开无法区分的问题。

**保活包携带内容版本号，版本未变才续命。** 需要改协议与 Rust 发送面；`receivedAt` 已经是「这一份内容仍在」的充分证据，无需新字段。

## Consequences

来源持续存活时条目不再被回收，也就不存在「重建 → 展开 3 秒」的抖动。停止收到报文一个展示时限后照常回收，因此来源真正结束时行为不变。

`updatedAt` 的语义收窄为内容变化时刻。除 `pruneSuperIslands` 外的读取方只有 `DesktopSuperIslandCard` 的计时器基准，该处本就要求内容变化时刻，语义因此更准。

两条时刻同时写入意味着 `SuperIslandEntry` 的两个默认值都取构造时刻；调用方只传其一也能工作，但同内容重发必须带新的 `receivedAt`，否则条目会按旧时刻回收。

## Deferred

本次只改存活判据。以下问题已核实、未修，各自独立：

- **三处时间数值各持一份。** Android 采样 `delay(30000)` 是字面量，与 `ReplicaTiming.SOURCE_REFRESH_INTERVAL_MS` 无编译期关联；Rust 保活 `SI_HEARTBEAT_MS = 8s` / `MEDIA_HEARTBEAT_MS = 6s` 为独立常量；列表通道另有 `delay(30_000L)`。改一处不会带动其它处。
- **保活余量偏薄。** 非媒体时限 12 秒对 8 秒保活只有 4 秒余量，而保活链路上还有 1 秒 tick 粒度、`on_state_query` 里可能阻塞的图片 URI 读取与发送队列排队；任一环节抖动叠加即穿透。
- **包过期窗口只按保活间隔论证。** `STATE_MAX_AGE_MS = 15s` 的约束说明只覆盖保活间隔，未计入查询回调自身的执行时间。
- **媒体与超级岛两套存活机制。** 媒体会话由 `sessionsFlow` 增删驱动，不参与 `pruneSuperIslands`；`MEDIA_VIEW_TTL_MS` 因此只是 Android 侧胶囊的常量，桌面媒体卡不受它约束。
- **按到期精确休眠未接线。** `nextSuperIslandExpiryInMs` 在仓库内没有调用方，实际回收是 `OverlayClock` 固定 100ms 巡检。[2026-11-18 的时限收归记录](../architecture/2026-11-18-replica-timing-single-source.md)所述的「按最近到期时刻休眠、上下界钳在 [50ms, NON_MEDIA_VIEW_TTL_MS]」并未落地。

## Testing

`ReplicaExpiryTest` 覆盖阈值边界、媒体时限须长于刷新周期、保活重发推进存活时刻与 `remainingMs` 零钳制。`OverlayAutoDismissTest` 覆盖：过期条目被移除、同内容保活重发推进 `receivedAt` 但保留 `updatedAt`、越过首个时限后仍存活、停止重发一个时限后回收、内容变化同时刷新两条时刻、重复通知不重复入队。
