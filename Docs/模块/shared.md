# `:shared`

KMP 公共界面层，全部代码位于 `commonMain`（android 与 jvm 双目标，无平台源集）。

包根为 `notifyrelay.shared.*`，分为四类：

| 源包 | 内容 |
|---|---|
| `ui/navigation` | `Navigator`、`Route`、`HistoryTabs`（历史大页的子页下标与切页请求）、`rememberNavigator` |
| `ui/screen` | `MainScreen`、`DeviceListScreen`、`HistoryScreen`、`DeviceForwardScreen`、`SettingsScreen` 及其 Port（`MainScreenPort`、`SettingsPort`、`DeviceListPort`） |
| `ui/pages`、`ui/dialog`、`ui/guide`、`ui/common` | 各功能页、对话框与公共组件（`ScrollableTopAppBarPage`、`DoubleClickConfirmButton`、`SwipeToDeleteContainer`、`NotifyRelayTheme`、`deviceIconFontFamily`、`DebugFlags` 等）；`SuperIslandHistory*`、`FileTransferHistoryScreen`、`ChatTest`、`SuperIslandSettings`、`DeveloperModeScreen` 均为公共页面，平台专属动作经槽位注入 |
| `ui/viewmodel` | `RemoteFilterViewModel`、`NotificationHistoryViewModel`、`SuperIslandHistoryViewModel`、`DevicePortsViewModel`、`AppIconViewModel`、`LocalAppsViewModel`、`RemoteAppsViewModel`、`AppPickerViewModel`、`AudioRelayViewModel`、`MediaControlViewModel`、`SuperIslandSettingsViewModel` |
| `ui/port` | 界面能力端口：`ToastPort`、`ClipboardPort`、`IntentLaunchPort`、`ThemePort`、`SystemBarPort`、`BitmapPort`、`PreferencePort`、`ImageDecodePort`、`ClipboardSyncPort`、`FileSharePort`、`FileTransferHistoryPort`（实现 `StoredFileTransferHistoryPort` 两端共用） |
| `feature/appslist` | `AppIconPort`、`LocalAppsPort`、`PinnedAppsPort` 及其 Registry，`SharedAppIcon` |
| `feature/device/pairing` | `PairingViewModel`、`PairingDependencies` |
| `feature/notification/superisland` | `ComposeFloatingView`、`ReplicaDisplayCache`、`LocalSuperIslandTracker` |
| `ui/update` | 检测更新编排 `UpdatePlatform` / `rememberUpdateCheck` 与预发布开关；`ui/screen/AboutScreen` 为两端共用的关于页 |

ViewModel 构造依赖平台端口，默认值统一由 `ui/viewmodel/ViewModelFactories.kt` 经端口注册表装配，调用方使用 `= xxxViewModel()` 即可。

判定口径：不含 `android.*`、`java.*`、`Context`、`org.json`；允许依赖 `:data` 的仓储门面（Room 与序列化细节不暴露给 UI）。

资源位于 `shared/src/commonMain/composeResources/`：`drawable/app_icon.svg` 为两端共用的矢量图标（桌面端按尺寸栅格化），`font/segsmdl2.ttf` 是 `BatteryIconConverter` 私有区字符的必需渲染字体。
