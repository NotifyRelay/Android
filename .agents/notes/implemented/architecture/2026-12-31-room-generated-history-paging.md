# Agent Note: 超级岛历史与桌面通知的分页改由 Room 生成分页源

Status: implemented

## Problem

`GroupedPagingSource` 是自研的分页骨架：首次 `loadGroups()` 全量取回全部分组头部并缓存，后续翻页只按 offset 切片。它不接入 Room 的 `InvalidationTracker`，数据变化只能靠外部刷新信号重建整个 `Pager`；分组头部缓存也把全部分组装进内存。

## Decision

**超级岛历史、桌面通知与 Android 通知历史的分页全部改由 Room 生成 `LimitOffsetPagingSource`。** `SuperIslandHistoryDao.getGroupRowsPagingSource()` 返回按 `groupPackage` 分组的分页源；`NotificationRecordDao.getGroupRowsPagingSource(deviceUuid)` 返回按 `groupPackage` 分组的 `NotificationGroupRow`（分组键、总条数、最新时刻），分页（LIMIT/OFFSET）与失效由 Room 生成。

**Android 通知历史把映射后的分组键落库为 `groupPackage` 列。** 通知记录写入时按 `RemoteFilterPort.mapToLocalPackage` 计算并写入 `groupPackage`；过滤配置同步到 Rust 成功后，`NotificationRecordRepository.refreshGroupPackages()` 按去重后的原始包名批量回填历史行。v18 迁移把存量行的 `groupPackage` 初始化为 `packageName`（恒等映射），应用启动后再按当前映射回填。

**分页源只负责按页装配头部。** `SuperIslandHistoryPagingSource`、`NotificationHistoryPagingSource` 与 `DesktopNotificationPagingSource` 都委托 Room 生成的分页源并在 `load` 中按本页分组键批量查询头部（`getPreviewsForGroups` / `getPreviewsForPackages`，每组前 3 条）；`getRefreshKey` 以当前锚点转发给 Room 分页源。Android 通知历史不再在内存中按原包名聚合，`GroupedPagingSource` 与 `GroupPreview` 已删除。

## Alternatives considered

**按原包名分页后再合并映射组。** 同一映射组的多个原包名可能跨页，组会被拆开或重复，破坏「每组只出现一次」。

**保留 `GroupedPagingSource` 给 Android 通知历史。** 需要维护第二套内存聚合与缓存，且不接 Room 失效跟踪；改为落库 `groupPackage` 后与桌面、超级岛走同一条 Room 分页路径。

## Consequences

`groupPackage` 成为通知历史的分组键：映射配置变化时需要一次批量 UPDATE 回填（按去重包名逐个更新，量级为包名数）；Rust 未就绪时写入与回填使用恒等映射，配置同步成功后再修正。

`GroupedPagingSource` 全部移除；`HistoryPagingPort.pagingSource` 不再接收 `installedPackages` 参数。

本记录部分取代 [历史列表按分组头部一次取回](2026-11-29-history-grouped-head-loading.md)：该记录中「`GroupedPagingSource` 把结果缓存切片」与「桌面端 `DesktopNotificationPagingSource` 同步改用它」两处事实已不成立，其余分组键、图片引用、组内懒加载与刷新去重决策继续有效。

## Testing

`HistoryGroupedQueryTest`（`:data:commonTest`）覆盖分组查询口径；`:data:jvmTest`、`:desktop:compileKotlinJvm`、`:shared:compileKotlinJvm` 与 `:app:compileDebugKotlin` 全部通过。
