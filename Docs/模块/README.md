# 模块清单

本文是模块清单与依赖关系，每模块的文件用途、类职责与公开方法在各模块页。目录树与文件清单由 CodeGraph 实时提供，本文不罗列；[原因](../../.agents/notes/implemented/process/2026-10-09-file-purpose-doc-scope.md)。

## 项目概览

### 项目信息

| 项 | 值 |
|---|---|
| 项目名（rootProject） | `NotifyRelay` |
| 仓库根目录 | `Android/`（工作区 `E:\GitHubCode\01Main\NotifyRelay\Android`） |
| 应用 ID | `com.xzyht.notifyrelay` |
| `:app` namespace | `com.xzyht.notifyrelay` |
| compileSdk / targetSdk | 37.2（在 `settings.gradle.kts` 统一声明） / 37 |
| `:app` / `:shared` minSdk | 33（Android 13，miuix-blur 的下限） |
| `:base` / `:data` / `:superislandui` / `:checkupdata` minSdk | 29（取 `libs.versions.minSdk`） |
| `:core` minSdk | 29（源码目录 `core/`） |
| `:scrcpy` minSdk | 26（子模块自带配置） |
| 模块数量 | 11 个 |

### 模块总表

| 模块 | namespace | 说明 | 是否 Git 子模块 |
|---|---|---|---|
| `:app` | `com.xzyht.notifyrelay` | 主应用；Android 应用模块，承载 Manifest 组件与各端口实现 | 否 |
| `:desktop` | — | 桌面端入口；KMP 库（jvm 单目标），复用 `:shared` 界面与各端口 | 否 |
| `:overlay-api` | `com.xzyht.notifyrelay.overlay.api` | 叠加层扩展点契约；KMP 库（jvm 单目标），只放数据模型与能力接口，无实现 | 否 |
| `:base` | `com.xzyht.notifyrelay.base` | 基础设施层；KMP 库（android + jvm 双目标），日志/时间/摘要/文本/颜色工具在 commonMain，平台工具在 androidMain | 否 |
| `:domain` | `com.xzyht.notifyrelay.domain` | 领域层；KMP 库（android + jvm 双目标），领域模型与端口契约全在 commonMain | 否 |
| `:data` | `com.xzyht.notifyrelay.data` | 数据层；KMP 库（android + jvm 双目标），Room 声明、迁移与存储/仓储逻辑在 commonMain，平台差异在 androidMain/jvmMain | 否 |
| `:shared` | `com.xzyht.notifyrelay.shared` | 公共界面层；KMP 库（android + jvm 双目标），页面/组件/ViewModel 全在 commonMain | 否 |
| `:superislandui` | `com.xzyht.notifyrelay.superislandui` | 超级岛（SuperIsland）悬浮 UI 渲染；KMP 库（android + jvm 双目标），平台无关代码在 commonMain | 否 |
| `:checkupdata` | `github.xzynine.checkupdata` | 更新检查；KMP 库（android + jvm 双目标），全部逻辑在 commonMain，平台差异在 androidMain/jvmMain | 是 |
| `:scrcpy` | `io.github.miuzarte.scrcpyforandroid` | Scrcpy 引擎、原生 ADB、视频表面与触摸注入、录制；Android 库，不含界面 | 是 |
| `:core` | `com.xzyht.notifyrelay.core` | Rust 核心 UniFFI 绑定；KMP 库（android + jvm 双目标），`NativeCore` 门面与绑定 expect 声明在 commonMain | 否（内含 `notify-relay-core` 子模块） |

`:core` 的 Gradle 模块名与源码目录不同名，`settings.gradle.kts` 中以 `project(":core").projectDir = file("nativecore")` 重定向。

LSPosed 模块位于平级独立仓库 `NotifyRelay-LSP`（独立 APK，不参与本仓库构建）。

子模块配置（`.gitmodules`）：

- `checkupdata` → `git@github.com:xzy-nine-common/checkupdata-android.git`（branch `main`）
- `scrcpy` → `git@github.com:xzy-nine/ScrcpyForAndroid.git`（branch `library`）
- `core/notify-relay-core` → `https://github.com/NotifyRelay/core.git`（branch `main`）
- `desktop/winbridge` → `https://github.com/NotifyRelay/WinBridge.git`（branch `main`；Windows 原生实现：系统媒体会话、本机通知、系统声音采集与共享目标入口，UniFFI 导出）
- `desktop/device-battery-lib` → `https://github.com/xzy-nine/device-battery-lib.git`（HID++ 电量枚举，UniFFI 导出）

根 `build.gradle.kts` 对 `checkupdata`/`scrcpy` 不应用 ktlint。

### 依赖关系

```
:app ──┬── :shared ────┬── :base（基础设施层）
       │               ├── :domain（领域模型与端口契约）
       │               ├── :data（数据层仓储；超级岛设置与历史分页共用）
       │               ├── :superislandui（超级岛渲染）
       │               └── :checkupdata（更新检查）
       ├── :domain ──────────── :base
       ├── :data ────────────┬── :base
       │                     └── :domain
       ├── :core ────────────┬── :base（Rust 核心，源码目录 core/）
       │                     ├── :domain
       │                     └── :data
       ├── :superislandui ───┬── :base
       │                     └── :data
       ├── :checkupdata        （无内部依赖）
       └── :scrcpy ──────────┬── :base
                             ├── :domain
                             └── :data
:desktop ──┬── :shared、:superislandui
           ├── :domain、:data、:core
           └── :base、:checkupdata、:overlay-api
```

`:base` 为最底层（无内部依赖）；`:domain` 只依赖 `:base`；`:data` 依赖 `:base` 与 `:domain`；`:shared` 依赖 `:base`、`:domain`、`:data`、`:superislandui` 与 `:checkupdata`。

`:overlay-api` 无内部依赖，只被 `:desktop` 消费。

`:scrcpy` 与 `:shared` 之间无依赖：屏幕镜像界面在 `:shared`，引擎与触摸在 `:scrcpy`，`:app` 同时依赖两者并经端口注入。

`:data` 不依赖 `:shared` 与 `:core`；需要 Rust 过滤能力与已安装包集合时经 `:domain` 的 `NativeFilterPort` / `InstalledPackagesPort` 注入。

`buildSrc/` 为 Gradle 构建辅助工程。Rust 侧代码位于 `core/notify-relay-core`。

---

## 各模块包根

| 模块 | 包根 |
|---|---|
| `:app` | `app/src/main/java/notifyrelay/app/` |
| `:desktop` | `desktop/src/jvmMain/kotlin/notifyrelay/desktop/` |
| `:overlay-api` | `overlay-api/src/jvmMain/kotlin/notifyrelay/overlay/api/` |
| `:base` | commonMain：`base/src/commonMain/kotlin/notifyrelay/base/`；androidMain：`base/src/androidMain/kotlin/notifyrelay/base/`；jvmMain：`base/src/jvmMain/kotlin/notifyrelay/base/` |
| `:domain` | commonMain：`domain/src/commonMain/kotlin/notifyrelay/domain/` |
| `:data` | commonMain：`data/src/commonMain/kotlin/notifyrelay/data/`；androidMain：`data/src/androidMain/kotlin/notifyrelay/data/`；jvmMain：`data/src/jvmMain/kotlin/notifyrelay/data/` |
| `:superislandui` | commonMain：`superislandui/src/commonMain/kotlin/github/xzynine/superislandui/`；androidMain：`superislandui/src/androidMain/kotlin/github/xzynine/superislandui/` |
| `:checkupdata` | commonMain：`checkupdata/src/commonMain/kotlin/github/xzynine/checkupdata/`；androidMain：`checkupdata/src/androidMain/kotlin/github/xzynine/checkupdata/`；jvmMain：`checkupdata/src/jvmMain/kotlin/github/xzynine/checkupdata/` |
| `:scrcpy` | `scrcpy/src/main/java/io/github/miuzarte/scrcpyforandroid/` |
| `:core` | commonMain：`core/src/commonMain/kotlin/com/xzyht/notifyrelay/core/`；androidMain：`core/src/androidMain/kotlin/com/xzyht/notifyrelay/core/`（绑定生成物位于 `core/build/generated/uniffi-kmp/`） |

`:checkupdata`、`:scrcpy` 为 Git 子模块，代码在其各自仓库维护。

---

## 各模块详细页

| 模块 | 详细页 |
|---|---|
| `app` | [app](./app.md) |
| `base` | [base](./base.md) |
| `checkupdata` | [checkupdata](./checkupdata.md) |
| `core` | [core](./core.md) |
| `data` | [data](./data.md) |
| `desktop` | [desktop](./desktop.md) |
| `domain` | [domain](./domain.md) |
| `lsp` | [lsp](./lsp.md) |
| `overlay-api` | [overlay-api](./overlay-api.md) |
| `shared` | [shared](./shared.md)，[玻璃分流层](./shared/玻璃分流层.md) |
| `superislandui` | [superislandui](./superislandui.md) |

各页详述自己的模块：文件用途、类职责与公开方法。