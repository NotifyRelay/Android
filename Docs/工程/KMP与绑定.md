# KMP 与 Rust 绑定

本文是 Kotlin Multiplatform 写侧组织与 UniFFI 绑定链路的契约。模块结构见[模块结构](../机制/模块结构.md)，构建命令与环境见[构建与验证](./构建与验证.md)。

<a id="kmp-targets"></a>

## 模块目标

`:shared`、`:data`、`:domain`、`:base`、`:superislandui`、`:checkupdata`、`:core` 是 KMP 模块，均声明 android 与 jvm 目标；`:overlay-api` 与 `:desktop` 只有 jvm 目标，`:scrcpy` 是纯 Android 库。

<a id="kmp-source-layout"></a>

## 源集组织

commonMain 承载全部业务逻辑，平台差异经 `expect`/`actual` 或端口接口下移。已上移的组件：`:core` 的 `NativeCore`；`:superislandui` 的 `TextBitmapRenderer`、`ProgressBitmapRenderer`、`BitmapPool`、`CapsuleScrollManager`、`TextSplitter`、`SuperIslandData`。

<a id="kmp-constraints"></a>

## 三条硬约束

带成员的 `expect class` 不能用 `actual typealias` 实现（编译器报 `has no corresponding members`），需要成员时改用端口接口加平台同名门面。

KMP 库插件没有 `preBuild` 与 `jniLibs` DSL。前者挂到 `compileAndroidMain` 或 `androidPreBuild`；后者用 `androidComponents.onVariants { sources.jniLibs?.addStaticSourceDirectory(...) }`。

公开签名引用某依赖的类型时，该依赖必须用 `api` 声明。`:checkupdata` 的 kotlinx-serialization、`:core` 的 atomicfu 与 JNA 都属此列。

<a id="uniffi-versions"></a>

## UniFFI 版本

`core/notify-relay-core/Cargo.toml` 的 `uniffi` 与生成器内置的 `uniffi_bindgen` 必须精确同版本。当前 Gobley 0.3.7 对应 `uniffi = "=0.29.4"`。

<a id="uniffi-config"></a>

## `uniffi.toml`

键写在顶层根表：`package_name`、`cdylib_name`、`kotlin_multiplatform`、`kotlin_targets`。Gobley 的 `new_config` 对根表扁平反序列化，不读 `[bindings.kotlin]` 子表。

`kotlin_multiplatform = false` 输出 `main/kotlin` 且无 `expect`；`true` 输出 `commonMain`（`expect`）加目标源集（`actual`）。

<a id="uniffi-source-registration"></a>

## 源集注册

生成物经 `kotlin.sourceSets.getByName(...).kotlin.srcDir(...)` 注册进 `commonMain`、`androidMain` 与 `jvmMain`，各指向 `build/generated/uniffi-kmp/` 下对应输出目录。`java.srcDir` 不参与 Kotlin 编译。

生成物整体豁免 ktlint：`.editorconfig` 的 `[**/build/generated/**/*.{kt,kts}]` 配 `ktlint = disabled`，KSP、Compose 资源与后续生成器一并覆盖。

生成代码另需 `androidx.annotation`（`@RequiresApi`）与 `kotlinx.atomicfu`（`UniffiHandleMap` 计数器）。

<a id="uniffi-gradle"></a>

## Gradle 任务

`:core:uniffiBindgen` 挂到 `compileAndroidMain`、`androidPreBuild` 与 `compileKotlinJvm`（KMP 库插件不创建 `preBuild`），生成物写 `core/build/generated/uniffi-kmp`，不入版本库。`.so` 必须声明为 `inputs.file`，否则 Rust 导出面变化不会让任务 out-of-date。

<a id="uniffi-rust-side"></a>

## Rust 侧

core 只导出 UniFFI 面：`src/api/` 是唯一入口，`src/api/types.rs` 定义 record 与 enum，业务逻辑留在领域模块。

线协议报文由 Rust 序列化：构造入口返回 `WireMessage`，解析入口以报文为入参、record 为出参，失败以 `CoreError` 表达（Kotlin 侧改名为 `CoreException`）。设备间 DATA 帧走 QUIC 应用层帧，机密性由 TLS 1.3 提供。

`uniffi::export(callback_interface)` 的注册参数用 `Box<dyn Trait>`（0.29 未为 `Arc<dyn T>` 实现 `FfiConverterArc`）；同一类型可分多个导出 impl 块。

`Core::attach_context` 供集成测试驱动同一套导出接口。`log::set_logger` 只能成功一次且已被 `log_bridge::init` 占用，本层改写该桥的回调指针。

生成代码的 2 条 `Expression is unused` 警告来自模板的 `IntegrityCheckingUniffiLib`。

## 桌面端子模块库

`desktop/device-battery-lib` 与 `desktop/winbridge` 同由 UniFFI 生成，见[叠加层](../模块/desktop/叠加层.md)、[端口实现](../模块/desktop/端口实现.md)。
