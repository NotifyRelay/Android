# Agent Note: 超级岛历史与桌面通知的分页改由 Room 生成分页源

Status: implemented

## Problem

`GroupedPagingSource` 是自研的分页骨架：首次 `loadGroups()` 全量取回全部分组头部并缓存，后续翻页只按 offset 切片。它不接入 Room 的 `InvalidationTracker`，数据变化只能靠外部刷新信号重建整个 `Pager`；分组头部缓存也把全部分组装进内存。

## Decision

**超级岛历史与桌面通知的分页改由 Room 生成 `LimitOffsetPagingSource`。** `SuperIslandHistoryDao.getGroupRowsPagingSource()` 与 `NotificationRecordDao.getPackageRowsPagingSource(deviceUuid)` 返回 `PagingSource<Int, GroupRow>`，SQL 按分组键 `GROUP BY` 并带总数与最新时刻，分页（LIMIT/OFFSET）与失效由 Room 生成。

**分页源只负责按页装配头部。** `SuperIslandHistoryPagingSource` 与 `DesktopNotificationPagingSource` 不再继承 `GroupedPagingSource`，改为委托 Room 生成的分页源并在 `load` 中按本页分组键批量查询头部（`getPreviewsForGroups` / `getPreviewsForPackages`，每组前 3 条）；`getRefreshKey` 以当前锚点转发给 Room 分页源。每页 2 次查询：分组行一页 + 本页各分组头部。

**Android 通知历史保留 `GroupedPagingSource`。** 其分组键是 `mapToLocalPackage` 映射后的包名，多个原包名可合并为同一分组；映射由内存中的 Rust 端口提供，无法下推 SQL 的分组聚合，因此仍按原包名在内存中合并后缓存切片。

## Alternatives considered

**把映射后的包名落库新增一列。** 需要迁移与每次配置变更回填，且映射变更要重写历史行，代价高于保留一个内存聚合实现。

**按原包名分页后再合并映射组。** 同一映射组的多个原包名可能跨页，组会被拆开或重复，破坏「每组只出现一次」。

## Consequences

超级岛历史与桌面通知的分页源失去首屏一次查询取回全部分组头部的特性，改为每页按本页分组批量取头部；换来 Room 失效跟踪与不再缓存全部分组头部。

`GroupedPagingSource` 只剩 Android 通知历史一个使用方，其 `loadGroups` / `loadPage` 契约不变。

本记录部分取代 [历史列表按分组头部一次取回](2026-11-29-history-grouped-head-loading.md)：该记录中「`GroupedPagingSource` 把结果缓存切片」与「桌面端 `DesktopNotificationPagingSource` 同步改用它」两处事实已不成立，其余分组键、图片引用、组内懒加载与刷新去重决策继续有效。

## Testing

`HistoryGroupedQueryTest`（`:data:commonTest`）继续覆盖分组查询口径；`:data:jvmTest`、`:desktop:compileKotlinJvm`、`:shared:compileKotlinJvm` 与 `:app:compileDebugKotlin` 全部通过。
