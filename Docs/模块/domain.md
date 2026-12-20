# `:domain`

KMP 领域层，全部位于 `commonMain`，只依赖 `:base`。包根 `com.xzyht.notifyrelay.domain.*`。

| 源包 | 内容 |
|---|---|
| `feature/appslist` | `appMatchesQuery`、`LocalAppInfo`、`RemoteAppInfo`、`RemoteAppsPort`（+ `RemoteAppsPortRegistry`） |
| `feature/device/model` | `DeviceInfo` / `AuthInfo` / `PendingPairing`（同处 `DeviceModels.kt`）、`DeviceSnapshot`、`HandshakeRequest`、`SelectedDeviceInfo`、`DeviceNameCache` |
| `feature/device/service/contract` | `DevicePorts`（`HandshakeWaiterPort`、`AudioRelayControlPort` 等）、`DeviceQueryPort`、`DeviceAdminPort`、`DeviceMessagePort`、`DeviceChatPort`、`DevicePairingPort`、`DeviceAuthTablePort`、`DeviceSendPort`、`NotificationDataPort`、`DevicePortsProvider` |
| `feature/device/service/callback` | `HandshakeRequestHandler` |
| `feature/device/service/pairing` | `HandshakeWaiterRegistry` |
| `feature/device/pairing` | `PairingCorePort` |
| `feature/media` | `AudioRelayPort`（+ Registry）、`MediaControlPort`（+ Registry）、`MediaMessageReceiveMode`；`lyric/` 的 `SongRecognizer` 与歌词状态 |
| `feature/notification/filter` | `FilterEntry`、`LocalFilterPort`（+ Registry）、`RemoteFilterPort`（+ Registry）、`LocalForwardPort`（+ Registry） |
| `feature/notification/history` | `NotificationHistoryPort`、`SuperIslandHistoryPort`（+ 各自 Registry）、`NotificationHistoryEntry` / `GroupedNotifications` / `SuperIslandHistoryEntry` / `GroupedSuperIslandHistory`、`AppIconInfo` |
| `feature/notification/superisland` | `SuperIslandConfigPort`（+ Registry）、`SpecInjectionMode` |
| `feature/scrcpy/model` | `ScrcpySettings` / `ScrcpyOptions` / `ScrcpyDefaults` / `ScrcpyPresets` / `VirtualButtonLayout` / `ScrcpyPreferenceKeys`；JSON 读写在 `:data` 的 `ScrcpySettingsStore` |

各 `*PortRegistry` 为端口注入点：平台侧启动时 `install` 实现，公共端 UI/ViewModel 经 `current` 取用。
