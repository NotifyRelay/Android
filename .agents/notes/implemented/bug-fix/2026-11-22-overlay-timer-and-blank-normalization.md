# Agent Note: 叠加层计时状态被组合写入与空白字段两端不等价

Status: implemented

## Problem

桌面叠加层仍存在卡片不收起、条目不消失，以及两端对空串与 null 的处理不一致导致预置兜底文本与图标在一端失效。

**计时侧。** 超级岛展开态由 `SuperIslandExpansionState.isExpanded` 判定，而该方法在组合函数执行期间写入 `expandedAtMs` 与 `expandedFor`，并改写可观察标记。Compose 的组合阶段不保证这些写入被采纳，重组可能被跳过。同一状态下回收循环仍挂在组合树的 `LaunchedEffect` 上，而通知卡片的计时早已迁到 `OverlayClock`；两套机制并存，录制器重建会中断前者。

**空值侧。** Rust core 的 `parse_superisland_inbound` 对 `title`/`text` 判 `is_empty()`、对 `paramV2Raw` 判 `trim().is_empty()`、对 `pics` 值判 `is_empty()`，三处判据不同。桌面端 `parsePics` 只判 `isNullOrEmpty()`，而 `stringField` 判 `isNotBlank()`。Android 侧多处用 `isNotEmpty()` 挑选兜底文本。同一份内容里只含空白的字段，core 会输出空串、桌面端 `stringField` 输出 null、`parsePics` 又保留空串。下游按「非空白才展示」判空，因此含空白的字段会占住兜底位置，预置的标题、正文与图标都没有机会生效。

## Decision

**展开态组合期间只读。** `isExpanded(summaryOnly)` 只读取可观察标记并返回结果，不再写任何计时状态。内容变化的登记移入 `tick`，由持有者从 `DesktopOverlayStore` 现取内容标识与业务类型后调用；`revision` 改为 `mutableLongStateOf`，每次状态切换递增。

**回收与展开共用 `OverlayClock`。** `DesktopOverlayStore` 在初始化时向 `OverlayClock` 注册 `pruneSuperIslands`，组合树里的回收 `LaunchedEffect` 与其专用常量一并删除。到点变化从此只有一条驱动路径。

**空白与缺失同义。** core 的 `title` / `text` / `pics` 值一律改判 `trim().is_empty()`，与 `paramV2Raw` 对齐；桌面端 `parsePics` 改判 `isNullOrBlank()`；Android 侧挑选兜底文本的两处 `isNotEmpty()` 改判 `isNotBlank()`。

## Alternatives considered

**在 `isExpanded` 里保留写入，改用 `SideEffect` 延后提交。** `SideEffect` 每次成功重组后都会执行，会把「新内容」判定变成每帧重置计时，条目永不收起。判定必须由持有者在固定节奏上推进。

**保留组合树里的回收循环，只把超级岛展开态迁走。** 回收仍会在录制器重建时中断，条目不会被清理；两套时钟也继续并存，违背单一驱动路径。

**只在 core 侧统一判据，不改两端。** core 输出的空串仍会被桌面端 `parsePics` 保留，被 Android 的 `isNotEmpty()` 接受，兜底依旧不生效。判据必须在读取处同样成立。

**把空白字段继续当作有值，由下游各自兜底。** 每个渲染点都要重复判空白，且新增渲染点必然遗漏；在归一与读取边界一次性吸收更可靠。

## Consequences

叠加层到点变化只剩 `OverlayClock` 一条驱动：通知卡片的收起与移除、超级岛的展开与收起、超级岛的超时回收都在同一节奏上推进，录制器重建不再影响任何计时。

条目到达后展开存在一个巡检周期的延迟（当前 100ms），因为登记发生在 `tick` 而非组合期间。这换取的是组合阶段无副作用。

只含空白的标题、正文与图片项在两端都视为无值，预置兜底因此生效。代价是这类字段的原始空白不再出现在展示层，日志与协议层仍保留原文。

## Testing

`blank_fields_normalize_to_null`（core 单测）用全空白的标题、正文、paramV2 与三个图片项（空串、空白、有效）验证只有有效项被保留。`expansionStateIsReadOnlyDuringComposition`（`:desktop`）重复读取展开态并断言不变，再验证到点收起。`OverlayTimerRebuildTest` 的既有两例在录制器反复重建后仍断言通知卡片与超级岛都会收起。`:base` / `:desktop` / `:domain` 测试、三模块 ktlint、`cargo fmt` 与 `cargo clippy`、160 项 Rust 单测、`verify-all` 八项门禁全部通过。
