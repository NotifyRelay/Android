# Agent Note: 类型化 Preferences DataStore 与 v18 数据升级

Status: implemented

## Problem

旧偏好经 `Storage` 手写字符串化与 `StringSetJsonCodec` 编解码，所有值存为字符串；`app_config` 表在 DataStore 接管后仍保留；通知历史在 Android 端保留自研 `GroupedPagingSource` 做内存聚合。

## Decision

**偏好改用 `AppPreferences` 类型化 DataStore API。** `prefBoolean/prefInt/prefLong/prefFloat/prefString/prefStringSet` 构造类型化 `Preferences.Key`；读走进程内快照，写走挂起 `put/remove` 或后台 `set/removeAsync`。`Storage`、`StorageCore`、自写 `PreferencesStore`、`StringSetJsonCodec` 与 `Blocking` 已删除，全部调用点迁到 `AppPreferences`。

**旧值在 `DataMigration<Preferences>` 中迁移。** 启动时先用 `LegacyAppConfigReader` 以只读方式打开旧 Room 库并读出 `app_config` 键值；`PreferenceMigration` 按 `PreferenceSchema` 注册表把旧 DataStore 字符串与 `app_config` 行转成类型化键。空串、非法解析与旧 `remove` 写入的空串一律删除并告警，之后读取回落默认值。

**Room v18 删除 `app_config` 表并向 `notification_records` 增加 `groupPackage` 列与索引。** 迁移把存量行 `groupPackage` 初始化为 `packageName`；之后 `NotificationRecordStore` / `InboundNotificationProcessor` / `LocalNotificationForwardGateway` / 旧 JSON 迁移统一写入 `groupPackage`，过滤配置成功同步 Rust 后由 `NotificationRecordRepository.refreshGroupPackages()` 回填。Android 通知历史分页源改为委托 Room 的 `getGroupRowsPagingSource`，`GroupedPagingSource` 删除（取代 2026-12-31 记录中保留 Android 自研分页的部分）。

**设备名与快照兜底缓存改用 `androidx.collection.LruCache`。** `DeviceNameCache` 与 `DeviceSnapshotStore.displayFallback` 容量 500、LRU 淘汰，后者保留外部 `synchronized`。

## Alternatives considered

**保留 `Storage` 同步门面、只把内部换成 DataStore 类型化键。** 调用面保持不变但继续存在阻塞式存储调用与第二套键名映射；本实现把全部调用点迁到 `AppPreferences`，启动期仅保留一次平台数据层等待。

**把映射后的包名继续放在内存聚合、保留 `GroupedPagingSource`。** 需要维护第二套内存聚合与缓存，且不接 Room 失效跟踪；落库 `groupPackage` 后与超级岛、桌面共用 Room 生成的分页路径。

## Consequences

偏好键名与命名空间前缀保持不变；`remove` 后读取返回默认值，字符串集合改为原生 `Set<String>`，不再保证旧 JSON 字符串的插入顺序。映射配置变更需要一次按包名的批量 UPDATE；Rust 未就绪期间使用恒等映射，同步成功后修正。

## Testing

`AppPreferencesTest` 覆盖类型化读写往返、命名空间隔离、remove 回退默认值、旧字符串值迁移、非法值丢弃；`HistoryGroupedQueryTest` 保持分组查询口径；`:data:jvmTest` 与各模块编译通过。