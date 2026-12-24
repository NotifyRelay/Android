# 模块 API 版本边界

<a id="api-levels"></a>

<a id="package-layering"></a>

`:app` 与 `:shared` minSdk = 33（`miuix-blur` 下限），其余库模块 29，`:scrcpy` 26。不要为低于模块声明 minSdk 的版本写兼容代码。

`:core` 指 Android 原生核心（Rust FFI），源码目录为 `core/`，由 `settings.gradle.kts` 重定向。模块清单与职责见[文件用途基础说明](../../模块/README.md)。
