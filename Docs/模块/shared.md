# `:shared`

KMP 公共界面层，全部代码位于 `commonMain`（android 与 jvm 双目标，无平台源集）。包根为 `com.xzyht.notifyrelay.shared.*`。

| 源包 | 内容 |
|---|---|
| `ui/navigation` | `Navigator`、`Route`、`HistoryTabRequest`（`LocalHistoryTabRequest`）、`rememberNavigator` |
| `ui/pages/<域>` | 各功能页按域分包：`devicelist`（`MainScreen`、`DeviceListScreen`、`DeviceForwardScreen` 及其 Port）、`settings`（`SettingsScreen`、`TabbedScreen`、`ScrcpySettingsHost`）、`about`、`history`、`clipboard`、`media`、`appslist`、`remoteapps`、`scrcpy`、`superisland`、`chat` |
| `ui/dialog`、`ui/guide` | 对话框与引导页 |
| `ui/common/{layout,preference,glass,filetype,theme,format,runtime,battery}` | 公共组件按职责分包：布局容器（含 `WindowWidthClass` 窗口宽度分级与 `AppCenteredWidth` 正文限宽，见[大屏适配](../机制/大屏适配.md)）、偏好与弹窗封装、玻璃分流层、文件类型图标、主题度量、格式转换、运行时开关 |
| `ui/common/glass` | 玻璃分流层：`AppGlass` 门面、`GlassAppearance`、各 `App*` 玻璃组件与 `AppGlassHost`；见[子页](shared/玻璃分流层.md) |
| `platform/port/{clipboard,file,scrcpy,superisland,system}` | 端口契约按域分包：`ToastPort`、`ClipboardPort`、`ThemePort`、`GlassRenderPort`、`PreferencePort`、`FileSharePort`、`FileTransferHistoryPort` 与四组 scrcpy 端口等 |
| `feature/<域>` | 业务能力承载：`appslist`（`AppIconPort`、`LocalAppsPort`、`PinnedAppsPort` 及 Registry、`SharedAppIcon`）、`device/pairing`、`scrcpy`、`superisland` |
| `feature/<域>/viewmodel` | 各页面 ViewModel 按域归位；构造默认值由 `ViewModelFactories.kt` 经端口注册表装配，调用方写 `= xxxViewModel()` |

依赖可见性：`:data` 与 `:superislandui` 都用 `implementation`——公开签名里只出现 `:domain` 与 `:base` 的类型。scrcpy 配置模型已上提到 `:domain`，理由见[归属记录](../../.agents/notes/implemented/architecture/2026-12-04-scrcpy-config-model-promotion.md)。

资源位于 `composeResources/`：`app_icon.svg` 为两端共用的矢量图标（桌面端按尺寸栅格化），`ic_screen_mirroring.xml` 为屏幕镜像图标（`feature/scrcpy` 的 `SharedScrcpyIcon` 提供画笔与矢量字节），`file_type_*.xml` 为 50 个文件类型图标（48 种代码语言，另加 `apk` 与三维模型两类）。文件类型由 `ui/common/filetype` 的 `FileTypeIcon` 统一渲染，映射与字形见 `FileTypeTables`、`FileTypeResolver`、`FileTypeGlyphData`（源自 `@deepseek-ai/dsh-client-ui-primitives`，许可在根 `LICENSE`）。电池图标由 `ui/common/battery` 映射到 miuix `MiuixIcons.Symbol.BatteryNew*`：按 10% 档位分充电与未充电，0%~9% 归入 10% 档；`BatteryIcon` 按指定尺寸与颜色绘制，两端共用。