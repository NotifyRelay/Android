# Agent Note: 历史列表按分组头部一次取回

Status: implemented

## Problem

通知历史与超级岛历史的分组列表原来是「先查分组统计，再逐组取回该组全部条目」：首屏加载发出 1 次统计查询加每组各 1 次全量查询，每个分组都把整组条目（通知每包上限 80 条，超级岛全表上限 600 条）装进内存，而界面收起态只展示前 3 条。

分页键是分组下标，分组统计与组内条目分成两次查询后，两者之间新增一条记录就会让已加载的页错位；每次删除、清空与设备切换都重建整个 `Pager` 并全量重查。

## Decision

**分组列表只取分组头部。** 通知历史用 `NotificationRecordDao.getPreviewsByDevice`，超级岛历史用 `SuperIslandHistoryDao.getPreviewsByGroup`：窗口函数在同一次扫描里给出每组的头部条目、组内总数与组内序号，仓储按整批装配图片引用。首次加载只发一次查询，`GroupedPagingSource` 把结果按分组下标切片缓存，后续翻页不再访问数据库。超级岛历史与桌面通知的分页已改为 Room 生成的分页源，见 [超级岛历史与桌面通知的分页改由 Room 生成分页源](2026-12-31-room-generated-history-paging.md)。

**组内条目按展开懒加载。** 分组模型带 `totalCount`，收起态展示头部条目并按 `totalCount` 显示「共 N 条」；展开时端口经 `groupEntries(packageName)` 取整组一次，结果进 `groupEntriesCache`，收起再展开不再回源。数据变更信号同时清空该缓存。

**分组键集中在 SQL 与分页源两处表达。** 超级岛分组键在 SQL 中以 `COALESCE(NULLIF(mappedPackage, ''), NULLIF(originalPackage, ''), '(未知应用)')` 表达，统计、组内分页与按组删除共用同一表达式；通知分组键仍由 `mapToLocalPackage` 在生产端映射，不落库。`super_island_history` 增加 `(mappedPackage, id)` 与 `(originalPackage, id)` 索引，迁移 `MIGRATION_13_14` 只加索引不改数据。

**卡片只渲染。** 包名映射与图标缓存上提到列表层：`NotificationCard` 接收 `mappedPackageName` 与 `mappedAppIcon`，`SuperIslandHistoryListBlock` 接收 `appIconFor`。未传时回落原实现，转储页与桌面端调用点不受影响。

**刷新去重。** 设备切换只经 `deviceFlow` 触发一次分页重建，不再叠加 `refreshSignal`；表结构变化信号直接作为重建信号，不再额外自增。

## Alternatives considered

**按组做真正的二级分页（展开后继续翻页）。** 组内条数受每包留存上限约束，最多 80 / 600 条，一次取回只发一条查询；再引入一层分页状态、页键与占位会让缓存与刷新逻辑翻倍，收益只剩极端分组的滚动内存。

**给 `super_island_history` 增加一个持久化的分组键列。** 分组键是「映射包名优先」的派生值，落库后每次配置变更都要回填；索引加在参与表达式计算的真实列上已经能命中，不必承担回填与一致性维护。

**保留分组统计查询，只把组内全量改成取前 N。** 统计查询仍是一次全表 GROUP BY，与组内查询分开发出后仍存在两次查询之间的错位窗口；窗口函数把两者合并成一次扫描，代价是 SQL 需要 SQLite 3.25+ 的窗口函数支持。

**把 `NotificationCard` 的映射做成必传参数。** 转储页与桌面叠加层各有独立的取数路径，强制必传会迫使它们伪造空映射；可选参数让调用方按需提供，历史列表提供实值。

## Consequences

首屏加载从「1 + 分组数」次查询降到 1 次，且不再把整组条目装进内存；已加载页在数据变化时由信号整体重建，而不是靠分页键自愈。

`GroupedPagingSource` 的契约随之改变：子类实现 `loadGroups()` 与 `loadPage(groups)`，分组顺序在首次加载时定下，组内超出头部的条目不在分页流里。桌面端 `DesktopNotificationPagingSource` 与其后改为 Room 生成分页，见 [超级岛历史与桌面通知的分页改由 Room 生成分页源](2026-12-31-room-generated-history-paging.md)。

`getPackageCount` / `getUnknownPackageCount` / `getByPackage` / `getAllByPackage` / `deleteByPackage` 与仓储对应门面在处理未知包名与映射包名时各有分支，与新的分组键表达式并存会让「按组删除」与「按组展示」口径分叉，因此一并删除；`super_island_history` 的旧索引声明也不含分组键，由 `MIGRATION_13_14` 补上。

列表位置随数据源键重建：切换历史设备时 Pager 从第一页重查，旧滚动位置的下标会指向另一份数据，因此列表状态按设备键重建并回到顶部；同一设备内的增删保留当前位置。列表末尾留出与悬浮底栏等高的垫块，末条不被遮挡。

历史按**事件身份**合并：指纹由来源设备、包名、特征 ID、标题、正文与归一化后的参数构成，命中既有行时删旧行、按本次时刻写新行。参数归一化把随活动推进的字段替换为占位值——进度条每前进一格、计时误差每校准一次都会触发整包重发，它们不构成新事件；字段清单声明在 `:base` 的 `SuperIslandVolatileFields`，定义引用[超级岛模板库](../../../../Docs/参考/超级岛/模板库.md)。解析失败按原文参与指纹，宁可多存一条也不误合并。计时起点与总时长不归一化：它们改变即为另一次计时。

图片按引用计数存活：`super_island_images` 仍按内容哈希只存一行，存活条件改为被某条历史引用；历史合并、单条删除、按组删除、清空与 600 条裁剪之后回收无主图片（`deleteUnreferencedImages`）。包名绑定表继续存在，但不参与存活判定——它记录的是「包名 + 图片键」最近一次取值，不是历史行的所有权凭证。原先按 `lastUpdated` 保留最近 N 张的裁剪会删掉仍在展示的图片，已移除。

## Testing

`HistoryGroupedQueryTest`（`:data:commonTest`）覆盖头部条数与组内总数两个口径、组内序号从 1 起按时间倒序、分组键的映射优先与未知兜底、按组取页的跨包名合并，以及按组删除只影响目标组。`SuperIslandHistoryImageBindingTest` 继续覆盖图片引用往返与 v9→v10 迁移。`:data:jvmTest`、`:data:compileKotlinJvm`、`:shared:compileKotlinJvm`、`:desktop:compileKotlinJvm` 与 `:app:compileDebugKotlin` 全部通过。
