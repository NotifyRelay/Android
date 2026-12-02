# `:base`

KMP 基础设施层。平台无关部分（`Logger`、`Clock`、`TimeZone`、`DigestUtils`、`TextUtils`、`ColorUtils`、`DataUrlUtils`、`MeasureTime`、`TimestampFormatter`、`BatteryIconConverter`、`FilterConfigDefaults`、`SuperIslandStorageKeys`、`SuperIslandVolatileFields`、`PlatformInfo`）位于 `base/src/commonMain/`；Android 平台工具（依赖 `Context`/`PackageManager`/`Bitmap`/`Window`/`Keystore` 等）位于 `base/src/androidMain/`；JVM `actual` 位于 `base/src/jvmMain/`。日志统一用 `notifyrelay.base.log.Logger`。

| 文件 | 类/对象 | 主要公开方法 |
|---|---|---|
| `AppListHelper.kt` | `enum class InstalledAppsFilter` + `object AppListHelper` | `InstalledAppsFilter.accepts(context, appInfo)`；`queryInstalledApplications(context, flags, filter)`, `getInstalledApplications(context)`, `canQueryApps(context)`, `getApplicationLabel(context, packageName)`, `getApplicationLabel(context, appInfo)` |
| `BatteryIconConverter.kt` | `object BatteryIconConverter` | `getBatteryIcon(...)`, `getBatteryColor(batteryLevel)` |
| `BatteryUtils.kt` | `object BatteryUtils` | `getBatteryLevel(context)`, `isCharging(context)` |
| `ClipboardUtils.kt` | `object ClipboardUtils` | `copyText(context, label, text)`（写系统剪贴板，失败返回 false） |
| `DeviceUtils.kt` | `object DeviceUtils` | `isTablet(context)`, `getLocalDeviceName(context)`（`sanitizeDisplayName` 为私有） |
| `GuidePermissionRequester.kt` | `class GuidePermissionRequester` | `requestPostNotifications()`, `requestQueryApps()`, `requestLocalNetwork()`, `requestBluetoothConnect()` |
| `IntentUtils.kt` | `object IntentUtils` | `startActivity(...)`(2 重载), `createIntent<T>()`, `createImplicitIntent(action)` |
| `PermissionHelper.kt` | `object PermissionHelper` | `checkAllPermissions()`, `detectMiuiOrPengpai(context)`, `checkOverlayPermission()`, `requestOverlayPermission()`, `checkNotificationListenerServiceCanStart()`, `getDeclaredPermissions()`, `isLocalNetworkPermissionRequired()`, `checkLocalNetworkPermission()`, `openAppDetailsSettings()`, `checkManageExternalStoragePermission()`, `requestManageExternalStoragePermission()`, `getDetailedOsVersion()`, `isVersionGreaterThan(...)`, `isDeviceLocked()`, `isAppInForeground()` |
| `SecureKeyStorage.kt` | `object SecureKeyStorage` | `encryptAndStore(...)`, `retrieveAndDecrypt(...)`, `removeKey(...)` |
| `ServiceManager.kt` | `object ServiceManager` | `startNotificationListenerService(context)`, `startAllServices(context)`（服务类名以常量 `NOTIFICATION_LISTENER_SERVICE_CLASS` 持有） |
| `SystemBarUtils.kt` | `object SystemBarUtils` | `setStatusBarColor(window, color, animate)`, `setNavigationBarColor(window, color, animate)`（反射降级，纯 Android 平台工具） |
| `ThemeSettingsManager.kt` | `object ThemeSettingsManager` | `fun interface ThemeChangeListener`, `getThemeBaseIndex(context)`, `setThemeBaseIndex(...)`, `addThemeChangeListener(...)`, `removeThemeChangeListener(...)`, `isGlassRenderEnabled(context)`, `setGlassRenderEnabled(...)`（玻璃渲染默认关） |
| `SuperIslandVolatileFields.kt` | `object SuperIslandVolatileFields` | 不构成新事件的重发字段路径，供历史指纹归一化；定义见[模板库](../参考/超级岛/模板库.md) |
| `SuperIslandImageUtils.kt` | `object SuperIslandImageUtils` | `resolveFallbackIconUrl(picMap)`, `parseSimpleHtmlToAnnotatedString(html)`（纯函数；`:superislandui` 与本模块共用） |
| `VersionUtils.kt` | `object VersionUtils` | `isVersionGreaterThan(version, target)`（纯字符串比较；`PermissionHelper` 同名方法委托到此） |
| `ToastUtils.kt` | `object ToastUtils` | `showShortToast(...)`, `showLongToast(...)` |
| `image/ImageUtils.kt` | `object ImageUtils` + 顶层扩展 | `decodeDataUrlToBitmap(...)`, `bitmapToBase64(bitmap)`, `bitmapToDataUri(bitmap)`, `bytesToDataUrl(bytes, mime)`, `loadBitmap(...)`, `scaleDown(bitmap, maxDimension)`；顶层扩展 `Drawable.toBitmapOrDefault(fallbackSize)`, `Bitmap.toPngByteArray()`。`isDataUrl`/`cleanDataUrl`/`parseColor`/`unescapeHtml` 实现在 `:shared`，此处为单行委托 |
