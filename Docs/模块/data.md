# `:data`

KMP 库。Room 声明（实体 / DAO / `@Database`）、仓储与存储逻辑、纯配置模型在 `data/src/commonMain/`；Room 打开与迁移（`AppDatabaseFactory`）在 `data/src/androidMain/`；旧存储迁移（`MigrationHelper`、`DeviceInfoManager`）在 `commonMain`。

存储统一入口为 `com.xzyht.notifyrelay.data.Storage`（无 `Context`）；Android 启动时由 `NotifyRelayApplication` 经 `DataLayerAndroid.initialize(context)` 注入仓库，此后各平台共用同一套存储逻辑。

| 文件 | 类/对象 | 主要公开方法 |
|---|---|---|
| `Storage.kt`（commonMain） | `object Storage` | 平台无关存储入口：`initialize` / `isInitialized` 与各类型读写（按 `Storage.PrefsType` 加键前缀；阻塞式，经 `runBlockingCommon`） |
| `StorageCore.kt`（commonMain） | `class StorageCore` | 存储核心的 `suspend` 实现 |
| `PreferencesStore.kt` | `PreferencesStore` 等 | 偏好后端：DataStore（初始化时迁移旧 `app_config` 表）与 Room 兼容入口 |
| `StringSetJsonCodec.kt`（commonMain） | `object StringSetJsonCodec` | `Set<String>` 的 JSON 数组编解码 |
| `Blocking.kt` / `Blocking.android.kt` | 顶层 `expect/actual fun runBlockingCommon` | 公共端阻塞执行入口 |
| `DataLayerAndroid.kt`（androidMain） | `object DataLayerAndroid` | Android 侧初始化与仓库构造 |
| `config/DeviceInfoManager.kt` | `object DeviceInfoManager` | `generateDeviceInfoFile(deviceUuid)` |
| `config/ScrcpySettingsStore.kt` | `object ScrcpySettingsStore` | 配置的 JSON 文档读写与旧逐键配置迁移；配置结构与默认值在 `:domain` 的 `feature/scrcpy/model` |
| `config/ScrcpyLegacySettings.kt` | `internal object ScrcpyLegacySettings` | 旧逐键配置的回读，仅供首次迁移使用 |
| `model/ScrcpyModels.kt` | `ConnectionTarget`, `OnlineDeviceInfo`, `SelectedDeviceInfo` | 数据模型 |
| `database/AppDatabase.kt`（commonMain） | `abstract class AppDatabase : RoomDatabase` | `@Database(15 实体, version = 17, exportSchema = false)`，配 9 个 DAO 访问器 |
| `database/AppDatabaseFactory.kt`（androidMain） | `object AppDatabaseFactory` | `getDatabase(context)`：构建 Builder、逐版本迁移与旧存储迁移 |
| `dao/AppConfigDao.kt` | `interface AppConfigDao` | 键值配置读写 |
| `dao/AppDao.kt` | `interface AppDao` | 应用表查询（含 Flow）、图标回写与过期清理 |
| `dao/AppDeviceDao.kt` | `interface AppDeviceDao` | 应用与设备的关联行（含 Flow 查询） |
| `dao/FilterListDao.kt` | `interface FilterListDao` | 黑白名单、过滤条目与包名分组的查询与批量替换 |
| `dao/NotificationRecordDao.kt` | `interface NotificationRecordDao` | 通知记录的查询、分页源、计数与删除 |
| `dao/SuperIslandHistoryDao.kt` | `interface SuperIslandHistoryDao` | 历史与图片关联的增删查（含分组预览与按组取页） |
| `dao/SuperIslandImageDao.kt` | `interface SuperIslandImageDao` | 图片按内容哈希去重与绑定；按引用回收无主图片 |
| `dao/SuperIslandMirrorFilterDao.kt` | `interface SuperIslandMirrorFilterDao` | 镜像过滤包名的启用集合与改写 |
| `dao/FileTransferHistoryDao.kt` | `interface FileTransferHistoryDao` | 传输历史的观察、写入、删除与裁剪 |
| `database/history/FileTransferHistoryStore.kt` | `object FileTransferHistoryStore` | 文件传输历史写入：`observe()`, `append(record)`（裁剪到 600 条）, `delete`, `clearAll` |
| `migration/MigrationHelper.kt` | `object MigrationHelper` | 旧存储到 Room 的逐类迁移（均为 `suspend`）与完成标记 |
| `repository/DatabaseRepository.kt`（commonMain） | `class DatabaseRepository` | 数据层装配入口：`initialize` / `isInitialized` / `getInstance`；暴露九个 DAO（`appConfigDao`、`appDao`、`appDeviceDao`、`filterListDao`、`fileTransferHistoryDao`、`notificationRecordDao`、`superIslandHistoryDao`、`superIslandImageDao`、`superIslandMirrorFilterDao`）与四个编排仓储；无转发方法 |
| `repository/AppRepository.kt`（commonMain） | `class AppRepository` | `upsertAppWithDevice`、`upsertAppsWithDevice`、`replaceLocalApps`（保留并恢复远程关联） |
| `repository/NotificationRecordRepository.kt`（commonMain） | `class NotificationRecordRepository` | `deleteOldestNotificationsByPackageAndDevice`、`saveNotificationWithLimit`（先写后裁剪） |
| `repository/SuperIslandHistoryRepository.kt`（commonMain） | `class SuperIslandHistoryRepository` | 历史与图片跨表编排：图片引用装配、保存时拆分 picMap 并按哈希去重、替换/删除/裁剪/清空后回收无主图片 |
| `repository/DeviceMigrationRepository.kt`（commonMain） | `class DeviceMigrationRepository` | `device_migration` 临时表读写与丢弃；表不存在按幂等 |
| `repository/applist/PinnedAppsRepository.kt` | `object PinnedAppsRepository` | 置顶应用的唯一持有者（`pinnedApps` 状态流与增删查，键 `pinned_apps_<uuid>` 存 `Storage`） |
| `filter/LocalFilterRepository.kt` | `object LocalFilterRepository : LocalFilterPort` | 本机过滤条目与开关；内置条目不可删除。**「是否应转发」的判定在 Rust core**，经 [`:domain`](domain.md) 的 `LocalForwardPort` 注入 |
| `filter/RemoteFilterRepository.kt` | `class RemoteFilterRepository : RemoteFilterPort` | 远端过滤配置的内存状态、名单增删改与包名映射（`save` 由 `Mutex` 串行化；Rust 未就绪时 fail-open）；内部 `RemoteFilterConfigCodec` 编码 Rust `setFilterConfig` JSON 与 `pkg\|keyword`，`RemoteFilterPersistence` 映射标量配置、黑白名单与包名组到 `Storage` 与数据库 |
| `config/SuperIslandConfigPolicy.kt` | `object SuperIslandConfigPolicy` | 超级岛配置的键、编码与互斥推导唯一实现（平台差异经 `FormFactorPort`） |
| `database/paging/GroupedPagingSource.kt` | `abstract class GroupedPagingSource<T>` + `GroupPreview` | 两个历史页共用的分组分页骨架；同目录 `SuperIslandHistoryPagingSource` 是其超级岛实现 |
| `database/history/SuperIslandContentFingerprint.kt` | `object SuperIslandContentFingerprint` | 历史事件身份：`of(...)` 算指纹，`normalize` 替换易变字段；解析失败按原文 |
| `database/history/SuperIslandHistoryStore.kt` | `object SuperIslandHistoryStore` | 历史写入与详情：`append(entry, onComplete)`（同一事件只留一条，时刻取最近）、`loadEntryDetail(id)`、`loadGroupEntries`、`clearAll()` |
