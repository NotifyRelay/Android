pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    // AGP 的设置层扩展：compileSdk 在此统一声明，各模块不再重复。
    id("com.android.settings") version "9.4.0"
}

/**
 * 编译期 SDK 统一在此声明。
 *
 * 取 37.2 是 miuix 0.9.5 与 androidx Compose 1.13.0 的 AAR 元数据下限；
 * targetSdk 与 minSdk 各模块取值不同，仍在模块的 defaultConfig 中声明。
 */
android {
    compileSdk {
        version =
            release(37) {
                minorApiLevel = 2
            }
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "NotifyRelay"
include(":app")
include(":desktop")
// KMP 公共端（Compose Multiplatform 公共代码）
include(":shared")
include(":domain")
include(":data")
include(":base")
include(":checkupdata")

include(":superislandui")
include(":scrcpy")
// 叠加层扩展点契约（纯接口与数据模型，无实现，仅桌面端消费）
include(":overlay-api")
// Rust 核心（UniFFI 绑定 + `notify-relay-core` 子模块）占用 `:core` 模块名；
// 源码目录仍为 nativecore/，子模块路径不变，仅做 Gradle 模块名映射。
// 原 `:core` 工具库（notifyrelay.core）已整体并入 `:base`（notifyrelay.base.util）。
include(":core")
project(":core").projectDir = file("nativecore")
// LSPosed 模块（启用超级岛鉴权绕过）已拆分为独立仓库 NotifyRelay-LSP 与独立 APK，
// 不再作为主应用模块参与构建；主应用重装不再触发其热重载。
// 仓库：https://github.com/NotifyRelay/NotifyRelay-LSP
