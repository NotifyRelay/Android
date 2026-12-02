# `:data`

KMP 库。源集分布：Room 声明（实体 / DAO / `@Database`）、仓储与存储逻辑、纯配置模型在 `data/src/commonMain/`；Room 打开与迁移（`AppDatabaseFactory`）、旧文件/首选项迁移（`MigrationHelper`、`PersistenceManager`、`DeviceInfoManager`）在 `data/src/androidMain/`。

存储统一入口为 `notifyrelay.data.Storage`（无 `Context`）；Android 进程启动时由 `NotifyRelayApplication` 经 `DataLayerAndroid.initialize(context)` 注入数据库仓库，此后各平台共用同一套存储逻辑。

| 文件 | 类/对象 | 主要公开方法 |
|---|---|---|
| `PersistenceManager.kt` | `object PersistenceManager` | 旧 JSON 记录读取与枚举 |
| `Storage.kt`（commonMain） | `object Storage` | 平台无关存储入口：`initialize` / `isInitialized` 与各类型读写（按 `Storage.PrefsType` 加键前缀；阻塞式，经 `runBlockingCommon`） |
| `StorageCore.kt`（commonMain） | `class StorageCore` | 存储核心的 `suspend` 实现 |
| `StringSetJsonCodec.kt`（commonMain） | `object StringSetJsonCodec` | `Set<String>` 的 JSON 数组编解码 |
| `Blocking.kt` / `Blocking.android.kt` | 顶层 `expect/actual fun runBlockingCommon` | 公共端阻塞执行入口（Android actual = `runBlocking`） |
| `DataLayerAndroid.kt`（androidMain） | `object DataLayerAndroid` | Android 侧初始化与仓库构造 |
| `FilterConfigDefaults.kt` | `object FilterConfigDefaults` | 过滤规则默认常量 |
| `config/DeviceInfoManager.kt` | `object DeviceInfoManager` | `generateDeviceInfoFile(context)` |
| `config/ScrcpySettings.kt` | `data class ScrcpySettings`、`enum ScrcpyDevicePreference` | 两端共用的 scrcpy 配置结构（`@Serializable`，字段即存储键） |
| `config/ScrcpySettingsStore.kt` | `object ScrcpySettingsStore` | 配置的 JSON 文档读写与旧逐键配置迁移 |
| `config/ScrcpyLegacySettings.kt` | `internal object ScrcpyLegacySettings` | 旧逐键配置的回读，仅供首次迁移使用 |
| `config/ScrcpyOptions.kt` | `object ScrcpyOptions` | 编解码器候选表、命令行参数生成、裁剪与虚拟显示参数拼装 |
| `config/VirtualButtonLayout.kt` | `enum VirtualButtonAction`、`data class VirtualButtonItem`、`object VirtualButtonLayout` | 虚拟按钮标识与布局编解码 |
| `config/ScrcpyDefaults.kt` | `object ScrcpyDefaults` | Scrcpy 配置项默认值 |
| `config/ScrcpyPreferenceKeys.kt` | `object ScrcpyPreferenceKeys` | Scrcpy 偏好键常量（旧逐键与工具路径键） |
| `config/ScrcpyPresets.kt` | `object ScrcpyPresets` | Scrcpy 预设档位 |
| `model/ScrcpyModels.kt` | `ConnectionTarget`, `OnlineDeviceInfo`, `SelectedDeviceInfo` | 数据模型 |
| `database/AppDatabase.kt`（commonMain） | `abstract class AppDatabase : RoomDatabase` | `@Database(15 实体, version = 16, exportSchema = false)`，每个实体各配一个 DAO 访问器 |
| `database/AppDatabaseFactory.kt`（androidMain） | `object AppDatabaseFactory` | `getDatabase(context)`：构建 Builder、逐版本迁移与旧存储迁移 |
| `dao/AppConfigDao.kt` | `interface AppConfigDao` | 键值配置的查询与读写 |
| `dao/AppDao.kt` | `interface AppDao` | 应用表查询（含 Flow）、图标回写与过期清理 |
| `dao/AppDeviceDao.kt` | `interface AppDeviceDao` | 应用与设备的关联行（含 Flow 查询） |
| `dao/FilterListDao.kt` | `interface FilterListDao` | 黑白名单、过滤条目与包名分组的查询与批量替换 |
| `dao/NotificationRecordDao.kt` | `interface NotificationRecordDao` | 通知记录的查询、分页源、计数与删除 |
| `dao/SuperIslandHistoryDao.kt` | `interface SuperIslandHistoryDao` | 历史与图片关联的增删查（含分组预览与按组取页） |
| `dao/SuperIslandImageDao.kt` | `interface SuperIslandImageDao` | 图片按内容哈希去重、绑定与过期清理 |
| `dao/SuperIslandMirrorFilterDao.kt` | `interface SuperIslandMirrorFilterDao` | 镜像过滤包名的启用集合与改写 |
| `dao/FileTransferHistoryDao.kt` | `interface FileTransferHistoryDao` | `observeAll(): Flow`, `insert`, `deleteById`, `clearAll`, `deleteOldest(keepCount)` |
| `database/history/FileTransferHistoryStore.kt` | `object FileTransferHistoryStore` | 文件传输历史写入：`observe()`, `append(record)`（裁剪到 600 条）, `delete`, `clearAll` |
| `migration/MigrationHelper.kt` | `object MigrationHelper` | 旧存储到 Room 的逐类迁移（均为 `suspend`）与完成标记 |
| `repository/DatabaseRepository.kt`（commonMain） | `open class DatabaseRepository` | 全部 DAO 的门面封装；`companion` 提供 `initialize` / `isInitialized` / `getInstance` |
| `repository/applist/PinnedAppsRepository.kt` | `object PinnedAppsRepository` | 置顶应用的唯一持有者（`pinnedApps` 状态流与增删查，键 `pinned_apps_<uuid>` 存 `Storage`） |
| `filter/LocalFilterRepository.kt` | `object LocalFilterRepository : LocalFilterPort` | 本机过滤条目与开关；内置条目不可删除。**「是否应转发」的判定在 Rust core**，经 [`:domain`](domain.md) 的 `LocalForwardPort` 注入 |
| `filter/RemoteFilterRepository.kt` | `class RemoteFilterRepository : RemoteFilterPort` | 远端过滤配置的读写、Rust 配置构建与包名映射（`load`/`save` 由 `Mutex` 串行化；Rust 未就绪时 fail-open） |
| `config/SuperIslandConfigPolicy.kt` | `object SuperIslandConfigPolicy` | 超级岛配置的键、编码与互斥推导唯一实现（平台差异经 `FormFactorPort`） |
| `repository/MirrorFilterRepository.kt` | `object MirrorFilterRepository` | 镜像过滤条目的默认集与增删改 |
| `database/paging/GroupedPagingSource.kt` | `abstract class GroupedPagingSource<T>` + `GroupPreview` | 两个历史页共用的分组分页骨架；同目录 `SuperIslandHistoryPagingSource` 是其超级岛实现 |
| `database/history/SuperIslandContentFingerprint.kt` | `object SuperIslandContentFingerprint` | 历史事件身份：`of(...)` 算指纹，`normalize` 替换易变字段；解析失败按原文 |
| `database/history/SuperIslandHistoryStore.kt` | `object SuperIslandHistoryStore` + `SuperIslandHistoryStoreEntry` | 历史写入与详情：`append(entry, onComplete)`（同一事件只留一条，时刻取最近）、`loadEntryDetail(id)`、`loadGroupEntries`、`clearAll()`、`migrateLegacyImages()`（经 `LegacyStoragePort`） |
