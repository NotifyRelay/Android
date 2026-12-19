// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.ktlint)
    // 固定 Kotlin Gradle 插件版本为 2.5.0，以读取 miuix (Kotlin 2.5.0) 编译的元数据。
    // 声明在 plugins 块而非 buildscript { classpath(...) }：后者拿不到版本目录；
    // apply false 只把 KGP 放进构建脚本 classpath，不应用插件。
    alias(libs.plugins.kotlin.android) apply false
    // KMP 公共端（:shared）
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.android.kotlin.multiplatform.library) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    // 开源许可数据：构建期扫描依赖生成 aboutlibraries.json，各模块自行应用
    alias(libs.plugins.aboutlibraries.android) apply false
    alias(libs.plugins.aboutlibraries) apply false
    base
}

// ktlint 由根项目与 9 个普通模块各自在 plugins 块声明；git 子模块（checkupdata/scrcpy）
// 不声明，代码在各自仓库维护与格式化。
//
// .editorconfig 只保留通用属性；ktlint 专用键经 additionalEditorconfig 传入，
// 避免 IDE 的 EditorConfig 支持对这些键报「不支持此属性」。插件按项目各自实例化扩展，
// 故根项目与各子项目都要配置同一份。
val ktlintEditorconfig =
    mapOf(
        "ktlint_code_style" to "ktlint_official",
        "ktlint_standard_function-naming" to "disabled",
        "ktlint_standard_backing-property-naming" to "disabled",
        "ktlint_standard_no-wildcard-imports" to "disabled",
    )

fun org.jlleitschuh.gradle.ktlint.KtlintExtension.applyProjectConventions() {
    additionalEditorconfig.set(ktlintEditorconfig)
    // 构建生成目录整体豁免：KSP、Compose 资源与 UniFFI 绑定均由工具模板产出。
    // 源目录各自成为过滤树的根，glob 匹配不到完整的 build/generated 前缀，故按绝对路径判断。
    filter {
        exclude("**/build/generated/**")
        exclude { element ->
            val path = element.file.absolutePath.replace('\\', '/')
            path.contains("/build/generated/")
        }
    }
}

ktlint {
    applyProjectConventions()
}

subprojects {
    plugins.withId("org.jlleitschuh.gradle.ktlint") {
        extensions.configure<org.jlleitschuh.gradle.ktlint.KtlintExtension> {
            applyProjectConventions()
        }
    }

    // JVM 目标统一到 26，与 app 模块的 jvmTarget 及 gradle-daemon-jvm.properties 的
    // toolchainVersion 一致。
    //
    // 不统一时各模块取 KGP 默认值（等于运行 Gradle 的 JVM 目标），随开发机与 CI 而变：
    // 目标较低的模块内联目标较高的依赖时，编译期报
    // 「Cannot inline bytecode built with JVM target X into bytecode ... JVM target Y」。
    // 工具链未安装时由 settings.gradle.kts 的 foojay 解析器按需下载。
    plugins.withId("org.jetbrains.kotlin.multiplatform") {
        extensions.configure<org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension> {
            jvmToolchain(26)
        }
    }
    plugins.withId("org.jetbrains.kotlin.android") {
        extensions.configure<org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension> {
            jvmToolchain(26)
        }
    }
}

// Guard: ensure we don't create kotlinLSPProjectDeps task multiple times.
// Some external init-scripts (used by Kotlin Language Server) may add the
// same task concurrently which causes a "task already exists" failure.
// Only register the task when it does not already exist.
if (tasks.findByName("kotlinLSPProjectDeps") == null) {
    tasks.register("kotlinLSPProjectDeps") {
        description = "为 Kotlin Language Server init 脚本提供的依赖收集占位任务"
    }
}

// Compatibility shim for Kotlin Language Server init scripts:
// Some LSP init scripts expect an 'androidCompileClasspath' configuration to exist
// in Android projects. Newer Android Gradle Plugin versions or some module types
// may not expose that configuration, causing the LSP script task to fail.
// Create a no-op configuration with that name on projects that don't have it so
// the dependency-collection task can safely query it.
gradle.projectsEvaluated {
    rootProject.allprojects.forEach { p ->
        try {
            if (p.configurations.findByName("androidCompileClasspath") == null) {
                p.configurations.create("androidCompileClasspath")
            }
        } catch (e: Exception) {
            // best-effort: ignore failures creating the shim
            p.logger.debug("Skip androidCompileClasspath shim for ${p.path}", e)
        }
    }
}

// 文档系统门禁：经 pnpm 运行 scripts/verify-all.ts。
// 首次运行前需要 `pnpm install`（Windows 下 Gradle 调用 pnpm.cmd，其余平台调用 pnpm）。
val verifyDocs =
    tasks.register<Exec>("verifyDocs") {
        group = "verification"
        description = "运行文档系统全部门禁（pnpm run verify-all）"
        executable = if (System.getProperty("os.name").contains("windows", ignoreCase = true)) "pnpm.cmd" else "pnpm"
        args("run", "verify-all")
        inputs.files(
            fileTree("Docs"),
            fileTree(".agents"),
            fileTree("scripts"),
            "AGENTS.md",
            "package.json",
            "pnpm-lock.yaml",
            "pnpm-workspace.yaml",
        )
        // 重复代码门禁的语料是全部 Kotlin、Rust 与 TypeScript 源码，必须一并声明为 inputs，
        // 否则只改源码时本任务被判为最新而跳过，门禁不会运行。
        inputs.files(
            listOf(
                "app",
                "base",
                "data",
                "desktop",
                "domain",
                "core",
                "overlay-api",
                "shared",
                "superislandui",
                "scrcpy",
                "checkupdata",
            ).map { module ->
                fileTree(module) {
                    include("**/*.kt", "**/*.kts", "**/*.rs", "**/*.ts")
                    exclude("**/build/**", "**/target/**", "**/node_modules/**")
                }
            },
            "build.gradle.kts",
            "settings.gradle.kts",
        )
    }

// `./gradlew check` 聚合全部验证：文档门禁与各模块 check 一起执行。
tasks.named("check") {
    dependsOn(verifyDocs)
}
