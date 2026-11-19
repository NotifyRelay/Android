# Agent Note: 拖动进度条后对端进度不同步

Status: implemented

## Problem

在 Android 端拖动播放进度条后，桌面叠加层的进度没有任何对应变化，往前拖与往后拖都一样。

根因是采样去重键不包含播放位置。两处去重都用同一组字段：

```kotlin
Objects.hash(title, artist, packageName, duration, artHash, playbackState)
```

拖动进度条只改变位置，这六项全都不变，于是 `hash` 与上次相同、整条采样被判为重复丢弃。位置永远到不了推送环节，与拖动方向无关。

去重存在两处：`MediaSessionMonitorService.updateMetadataIfPrimary`（宿主侧）与 `MediaControllerRegistry` 的 `onPlaybackStateChanged`（回调侧）。两处都必须带位置，只改一处仍会在另一处被拦掉。

同批还修了推算层的第二个缺陷。`PlaybackPositionTracker` 在暂停态一度用「读数与推算值取较大者」来避免读数滞后造成的回退，但 `max` 只能前进不能后退：暂停中往回拖会得到旧位置（实测 90000 拖到 10000 仍返回 94000）。跳转是正确行为，不应被任何抑制逻辑拦截。

以上是采样侧的两个缺陷，修好后仍存在第三个、也是持续时间最长的一个：进度在播放中也不再变化，暂停能立刻同步而位置纹丝不动。

现场 adb 取证给出了对照：平板 `dumpsys media_session` 显示 `position=863393`、`duration=887296`（97%），PC 收到的始终是同一份 `timerSysCur` 已冻结的报文，且同一份报文被重发十余次。`playing` 在报文中持续变化，进度三元组（`timerWhen` / `timerTotal` / `timerSystemCurrent`）却恒为首次 FULL 的值。

根因在 Rust core 的增量合并。`diff_island` 计算差量时只填 `title`、`text`、`param_v2_raw`、`coverUrl` 与 `isPlaying`，进度三元组不在其列。于是首次 FULL 携带进度，此后每次 delta 都不含进度字段，接收端 `merge_island` 按「缺失即沿用」保留最早那份，进度永久冻结。`isPlaying` 在差量里，所以暂停能同步——这条对照正是定位该缺陷的切入点。

## Decision

**去重键包含位置。** 抽出 `MediaSampleKey.of(...)`，位置按 1 秒粒度量化后参与。量化是必要的：平台可能给出毫秒级抖动的位置读数，逐毫秒参与会让每秒都产生新键，退化成高频上报。位置未知（负数）时不参与区分。宿主侧与回调侧统一调用它，避免两份口径各自漂移。

**跳转无条件生效。** `PlaybackPositionTracker` 在「读数变化」时直接采用新读数，不区分方向、不设上限比较。暂停态只有在读数未变化（平台尚未刷新）时才沿用基准时刻推算到的位置，避免读数滞后造成的回退；`anchorAtMs = 0` 表示冻结，重复调用不再外推。

**差量与合并都携带进度三元组。** `diff_island` 除展示字段外补 `timerWhen` / `timerTotal` / `timerSystemCurrent`，字段缺失或为 null 时不写入，让接收端沿用旧值；`merge_island` 对应合并，非 null 即覆盖。两侧必须配对，只补一侧会把字段写进差量却仍被接收端丢弃。

## Alternatives considered

**在去重键里移除播放态、只保留位置。** 会导致暂停/恢复不被识别——那同样不改元数据，是被刻意保留的字段。两者都需要，缺一都会丢事件。

**不量化位置、用原始毫秒参与。** 平台读数的细微抖动会被当成变化，推送频率退化到接近逐帧，与「计时器口径、低频推送」的设计相悖。

**让发送端在检测到跳转时绕过去重直接推送。** 需要在调用链上再加一条旁路，且宿主侧与回调侧都要判断；把位置纳入同一个键，两条路径一次性覆盖。

**暂停时用 `max(读数, 推算值)` 同时处理滞后与跳转。** 这正是被否掉的实现：`max` 无法区分「读数滞后」与「用户往回拖」，会把合法跳转一并压制。区分依据只能是「读数是否变化」。

**媒体状态不走增量、每次全量推送。** 能把问题掩掉，但媒体每 6 秒一次心跳、播放中位置持续变化，全量会显著放大包体；增量本身没有错，错在差量的字段集不完整。

**让接收端在 delta 缺失进度时主动请求 FULL 重发。** 会引入「反复请求」的放大：只要差量永远不含进度，每轮都请求一次，把一次缺陷放大成持续重同步。

## Consequences

拖动进度条（两个方向）与暂停/恢复都会触发一次推送，对端进度随之更新。稳态播放时位置每秒变化一次，因此每秒至多一次上报——比逐帧推送低得多，但不为零；这是「位置参与去重」的固有代价，也是接收端能及时看到跳转的前提。

`MediaSampleKey` 成为两处去重的唯一来源，新增参与去重的字段只改它一处。

`anchorAtMs = 0` 是冻结态哨兵：播放中恢复时由 `if (anchorAtMs <= 0L) anchorAtMs = nowMs` 重新对齐基准，新增分支必须维持该约束。

**进度一旦进入差量，媒体报文每次心跳都会携带它。** 这本来就是媒体的语义——位置无时无刻不在变——因此不存在额外的流量浪费；原先「不带」不是优化，是遗漏。

**`diff_island` 与 `merge_island` 的字段集必须同步演进。** 两者分处收发两侧，新增需要同步的字段时只改一处会静默丢字段，且症状是「该字段永不更新」而非报错，与本次缺陷完全同形。`media_position_survives_delta_roundtrip` 锁定了其中一组。

## Testing

`MediaSampleKeyTest`（`:app`）覆盖前拖、后拖、同位置、同秒内抖动、元数据变化、播放态变化与位置未知七种情形。`PlaybackSeekTest`（`:base`）覆盖播放中前拖/后拖、暂停中前拖/后拖，以及读数滞后时保留推算位置。修复前暂停中后拖实测 94000（应为 10000）。`:base:jvmTest`、`:desktop:jvmTest`、`:domain:jvmTest`、`:app:compileDebugKotlin` 与 ktlint 通过。

`media_position_survives_delta_roundtrip`（core 单测）推送两次不同位置的媒体状态，断言第二条为 delta 且含进度三元组，再经接收端合并，断言最终全量的位置为最新值。修复前该用例在两个断言上失败。
