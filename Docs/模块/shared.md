# `:shared`

KMP 公共界面层，全部代码位于 `commonMain`（android 与 jvm 双目标，无平台源集）。包根为 `notifyrelay.shared.*`。

| 源包 | 内容 |
|---|---|
| `ui/navigation` | `Navigator`、`Route`、`HistoryTabs`、`rememberNavigator` |
| `ui/screen` | `MainScreen`、`DeviceListScreen`、`HistoryScreen`、`DeviceForwardScreen`、`SettingsScreen` 及其 Port |
| `ui/pages`、`ui/dialog`、`ui/guide`、`ui/common` | 各功能页、对话框与公共组件（`ScrollableTopAppBarPage`、`DoubleClickConfirmButton`、`SwipeToDeleteContainer`、`DebugFlags` 等）；`SuperIslandHistory*`、`FileTransferHistoryScreen`、`ChatTest`、`DeveloperModeScreen` 为公共页面，平台专属动作经槽位注入 |
| `ui/common/glass` | 玻璃分流层：`AppGlass` 门面、`GlassAppearance`、`AppCard` / `AppTextField` / `AppDialogButton` / `AppBottomSheet` / `AppDropdownPreference` 的玻璃实现与 `AppGlassHost`；见[子页](shared/玻璃分流层.md) |
| `ui/common/filetype` | 文件类型图标：`FileTypeIcon` 渲染入口与 `FileTypeTables` / `FileTypeResolver` / `FileTypeGlyphData` 的映射与字形 |
| `ui/common/theme` | 主题与度量：`NotifyRelayTheme`、`UiSpacing`、`DeviceIconFont` |
| `ui/pages/scrcpy` | 屏幕镜像设备页、设置页、高级参数页、虚拟按钮排序页与全屏控制页；画面触摸、配置、会话分别走 `ScrcpyDisplayPort`、`ScrcpySettingsPort`、`ScrcpySessionPort` / `ScrcpyFullscreenSessionPort` |
| `ui/viewmodel` | 各页面 ViewModel；构造默认值由 `ViewModelFactories.kt` 经端口注册表装配，调用方写 `= xxxViewModel()` |
| `ui/port` | 端口：`ToastPort`、`ClipboardPort`、`ThemePort`、`GlassRenderPort`、`PreferencePort`、`ClipboardSyncPort`、`FileSharePort`、`FileTransferHistoryPort`（实现 `StoredFileTransferHistoryPort` 两端共用）与四组 scrcpy 端口等 |
| `feature/appslist` | `AppIconPort`、`LocalAppsPort`、`PinnedAppsPort` 及其 Registry，`RepositoryRemoteAppsPort`（端口中置顶成员转发到 `RepositoryPinnedAppsPort`），`SharedAppIcon` |
| `feature/device/pairing` | `PairingViewModel`、`PairingDependencies` |
| `feature/notification/superisland` | `ReplicaDisplayCache`、`LocalSuperIslandTracker` |
| `ui/update` | 检测更新编排 `UpdatePlatform` / `rememberUpdateCheck`；`ui/screen/AboutScreen` 为两端共用的关于页 |

判定口径：不含 `android.*`、`java.*`、`Context`、`org.json`；允许依赖 `:data` 的仓储门面（Room 与序列化细节不暴露给 UI）。

资源位于 `composeResources/`：`app_icon.svg` 为两端共用的矢量图标（桌面端按尺寸栅格化），`ic_screen_mirroring.xml` 为屏幕镜像图标（`feature/scrcpy` 的 `SharedScrcpyIcon` 提供画笔与矢量字节），`file_type_*.xml` 为 48 种代码语言的文件图标，`font/segsmdl2.ttf` 供 `BatteryIconConverter` 的私有区字符。文件类型由 `ui/common/filetype` 的 `FileTypeIcon` 统一渲染，映射与字形见 `FileTypeTables`、`FileTypeResolver`、`FileTypeGlyphData`（源自 `@deepseek-ai/dsh-client-ui-primitives`，许可在根 `LICENSE`）。