import org.gradle.api.tasks.PathSensitivity
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.serialization)
}

val rustCoreDir = project.projectDir.resolve("notify-relay-core")

// Rust 构建任务：通过 cargo-ndk 交叉编译生成 .so
// 依赖: cargo install cargo-ndk  &&  rustup target add aarch64-linux-android x86_64-linux-android
// / 所有影响 Rust 产物的输入，集中声明，避免漏项导致任务被判 UP-TO-DATE。
fun Task.declareRustInputs(
    coreDir: File,
    includeUniffiToml: Boolean,
) {
    inputs.dir(coreDir.resolve("src")).withPropertyName("rustSrc").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(coreDir.resolve("tests")).withPropertyName("rustTests").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs
        .dir(coreDir.resolve("third_party/MiPlayOut/miplay-core/src"))
        .withPropertyName("miplayCoreSrc")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs
        .dir(coreDir.resolve("third_party/MiPlayOn/src/FusionPlay.MiPlaySdk/src"))
        .withPropertyName("fusionPlaySdkSrc")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs
        .dir(coreDir.resolve("third_party/MiPlayOn/src/FusionPlay.AndroidIfAddrs/src"))
        .withPropertyName("fusionPlayIfAddrsSrc")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs
        .dir(coreDir.resolve("third_party/MiPlayOn/src/AirPlayReceiver.Core/src"))
        .withPropertyName("airplayReceiverSrc")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs
        .dir(coreDir.resolve("third_party/MiPlayOn/vendor/shairplay"))
        .withPropertyName("shairplaySrc")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file(coreDir.resolve("Cargo.toml")).withPropertyName("cargoToml")
    inputs.file(coreDir.resolve("Cargo.lock")).withPropertyName("cargoLock")
    inputs
        .files(
            coreDir.resolve("third_party/MiPlayOut/Cargo.toml"),
            coreDir.resolve("third_party/MiPlayOut/miplay-core/Cargo.toml"),
            coreDir.resolve("third_party/MiPlayOn/src/FusionPlay.MiPlaySdk/Cargo.toml"),
            coreDir.resolve("third_party/MiPlayOn/src/FusionPlay.AndroidIfAddrs/Cargo.toml"),
            coreDir.resolve("third_party/MiPlayOn/src/AirPlayReceiver.Core/Cargo.toml"),
            coreDir.resolve("third_party/MiPlayOn/src/AirPlayReceiver.Core/build.rs"),
            coreDir.resolve("third_party/MiPlayOn/src/AirPlayReceiver.Core/Cargo.lock"),
            coreDir.resolve("third_party/MiPlayOn/vendor/shairplay/Cargo.toml"),
        ).withPropertyName("miplaySubmoduleManifests")
    if (includeUniffiToml) {
        inputs.file(coreDir.resolve("uniffi.toml")).withPropertyName("uniffiToml")
    }
    // 构建脚本与仓库级配置也会改变产物
    inputs
        .files(coreDir.resolve("build.rs"), coreDir.resolve(".cargo/config.toml"))
        .withPropertyName("rustBuildConfig")
        .optional()
}

val rustBuild =
    tasks.register<Exec>("rustBuild") {
        description = "构建 Rust 核心库（需 cargo-ndk + NDK）"
        group = "rust"
        val outDir =
            project.layout.buildDirectory
                .dir("generated/rust/jniLibs")
                .get()
                .asFile
        doFirst {
            require(rustCoreDir.exists()) { "Rust 子模块未同步，请执行 git submodule update --init --recursive" }
            // 清空旧的 jniLibs，避免已移除依赖的 .so 继续留在静态源目录并被打包
            outDir.deleteRecursively()
        }
        declareRustInputs(rustCoreDir, includeUniffiToml = true)
        // 只声明真正的 ABI 产物为输出：整个目录含中间文件，会导致每次都判为过期
        outputs
            .files(
                outDir.resolve("arm64-v8a/libnotify_relay_core.so"),
                outDir.resolve("x86_64/libnotify_relay_core.so"),
                outDir.resolve("arm64-v8a/libc++_shared.so"),
                outDir.resolve("x86_64/libc++_shared.so"),
            ).withPropertyName("rustAndroidLibs")
        workingDir = rustCoreDir
        // 强制 cargo 在源码变化时真实重编（Gradle 的 UP-TO-DATE 只保证任务被调用）
        commandLine(
            "cargo",
            "ndk",
            "--link-libcxx-shared",
            "-t",
            "arm64-v8a",
            "-t",
            "x86_64",
            "-o",
            outDir.absolutePath,
            "build",
            "--release",
        )
        doLast {
            // 依赖 crate 的 cdylib 也会被 cargo-ndk 复制；只保留本模块导出的 .so 与 C++ 运行时。
            outDir
                .walkTopDown()
                .filter {
                    it.isFile &&
                        it.extension == "so" &&
                        it.name != "libnotify_relay_core.so" &&
                        it.name != "libc++_shared.so"
                }.forEach { it.delete() }
        }
    }

// 本机（host）Rust 构建：为 JVM/桌面端产出动态库（Windows 为 .dll，Linux/macOS 为 .so/.dylib）。
// 与 rustBuild（cargo-ndk 交叉编译 Android）互补，两者共用同一份 Rust 源码。
val hostRustBuild =
    tasks.register<Exec>("hostRustBuild") {
        description = "构建 Rust 核心库（本机 host 目标，供 JVM 桌面端使用）"
        group = "rust"
        doFirst {
            require(rustCoreDir.exists()) { "Rust 子模块未同步，请执行 git submodule update --init --recursive" }
        }
        declareRustInputs(rustCoreDir, includeUniffiToml = true)
        // 只声明动态库为输出：target/release 下还有 deps/build/incremental 等中间产物，
        // 声明整目录会让 Gradle 每次都判定「输出被外部修改」而无法正确缓存。
        val outDir = rustCoreDir.resolve("build/target/release")
        val hostLibName =
            when {
                org.gradle.internal.os.OperatingSystem
                    .current()
                    .isWindows -> "notify_relay_core.dll"
                org.gradle.internal.os.OperatingSystem
                    .current()
                    .isMacOsX -> "libnotify_relay_core.dylib"
                else -> "libnotify_relay_core.so"
            }
        outputs.file(outDir.resolve(hostLibName)).withPropertyName("rustHostLib")
        workingDir = rustCoreDir
        // crates.io 直连不可达，走 rsproxy 镜像（与本项目其它 Rust 构建一致）
        environment("CARGO_NET_OFFLINE", "false")
        environment("CARGO_REGISTRIES_CRATES_IO_PROTOCOL", "sparse")
        environment("CARGO_SOURCE_CRATES_IO_REPLACE_WITH", "rsproxy-sparse")
        environment("CARGO_SOURCE_RSPROXY_SPARSE_REGISTRY", "sparse+https://rsproxy.cn/index/")
        commandLine(
            "cargo",
            "build",
            "--release",
            "--target-dir",
            rustCoreDir.resolve("build/target").absolutePath,
        )
    }

// UniFFI 绑定生成（KMP 形态）：以 kotlin_multiplatform = true 的配置产出
// commonMain（expect 声明）与 androidMain（actual 实现）双目录结构。
// 工具为 gobley-uniffi-bindgen，需先执行:
//   cargo install gobley-uniffi-bindgen --version 0.3.7 --locked
// 生成物写入 build/generated/uniffi-kmp，作为独立 Kotlin 源码目录参与编译，不进入版本库。
val uniffiBindgen =
    tasks.register<Exec>("uniffiBindgen") {
        description = "由 Rust 库生成 UniFFI Kotlin 绑定（KMP 形态，需 gobley-uniffi-bindgen）"
        group = "rust"
        dependsOn(hostRustBuild)
        // 绑定从 host 动态库导出：Windows 为 .dll，Linux/macOS 为 .so/.dylib。
        val hostLibFile =
            rustCoreDir.resolve(
                "build/target/release/" +
                    when {
                        org.gradle.internal.os.OperatingSystem
                            .current()
                            .isWindows -> "notify_relay_core.dll"
                        org.gradle.internal.os.OperatingSystem
                            .current()
                            .isMacOsX -> "libnotify_relay_core.dylib"
                        else -> "libnotify_relay_core.so"
                    },
            )
        // KMP 配置文件位于本模块目录（仓库侧），不写入 notify-relay-core 子模块
        val configFile = project.projectDir.resolve("uniffi.kmp.toml")
        val outDir =
            project.layout.buildDirectory
                .dir("generated/uniffi-kmp")
                .get()
                .asFile
        inputs.file(configFile)
        inputs.files(rustCoreDir.resolve("Cargo.lock"))
        // .so 是真正的输入：Rust 侧导出面变化时其内容随之改变，
        // 未声明会导致本任务被判定 UP-TO-DATE 而沿用旧绑定。
        inputs.file(hostLibFile)
        outputs.dir(outDir)
        doFirst {
            require(hostLibFile.exists()) { "Rust 产物缺失：$hostLibFile（请先执行 :core:hostRustBuild）" }
            outDir.deleteRecursively()
            outDir.mkdirs()
        }
        commandLine(
            "gobley-uniffi-bindgen",
            "--library",
            "--config",
            configFile.absolutePath,
            "--out-dir",
            outDir.absolutePath,
            hostLibFile.absolutePath,
        )
    }

// 将 Rust 构建与绑定生成挂钩到 Gradle 构建生命周期，确保在编译前就绪。
// KMP 库插件不创建 preBuild 任务，故挂到 Android 目标的编译任务上。
// Android 目标需要交叉编译的 .so；JVM 目标只需要 host 动态库 + 绑定。
// 分开挂依赖，避免 JVM 构建被强制做一次昂贵的 cargo-ndk 交叉编译。
tasks.matching { it.name == "compileAndroidMain" || it.name == "androidPreBuild" }.configureEach {
    dependsOn(rustBuild)
}
tasks.matching { it.name == "compileAndroidMain" || it.name == "androidPreBuild" || it.name == "compileKotlinJvm" }.configureEach {
    dependsOn(uniffiBindgen)
}

kotlin {
    // JVM 目标：桌面端通过 UniFFI 生成的 jvmMain 绑定访问 Rust 核心
    jvm {
        compilerOptions {
            freeCompilerArgs.add("-Xexpect-actual-classes")
        }
    }

    android {
        namespace = "com.xzyht.notifyrelay.core"
        minSdk = 29

        compilerOptions {
            // UniFFI 生成物以 expect/actual class 承载 Core 类型（官方 Beta 特性）
            freeCompilerArgs.add("-Xexpect-actual-classes")
        }

        // Rust 产物以 .so 形式随 AAR 分发，需声明不压缩
        androidResources {
            noCompress += listOf("so")
        }

        // 启用测试编译，使 KGP 默认创建的 commonTest 源集被挂到 Android 目标的 compilation 上
        withHostTest {
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.androidx.collection)
            // 公开签名使用 kotlinx.serialization.json 类型
            api(libs.kotlinx.serialization.json)

            // NativeCore.coreRef 使用 atomicfu 的 AtomicRef；UniFFI 生成的绑定亦依赖其原子类型
            api(libs.atomicfu)

            // 日志通道
            api(project(":base"))

            // 领域模型与端口契约
            api(project(":domain"))

            // 设备连接与配对的状态/仓储访问
            api(project(":data"))

            // 设备状态刷新与回调处理使用协程
            api(libs.kotlinx.coroutines.core)
        }

        jvmMain.dependencies {
            // UniFFI 生成的 JVM 绑定经 JNA 加载本机动态库（与 Android 同源，均为纯 JNA）
            api("net.java.dev.jna:jna:${libs.versions.jna.get()}")
        }

        androidMain.dependencies {
            // UniFFI 生成的 Android 绑定经 JNA 加载 .so（api 传递给消费模块）
            api("net.java.dev.jna:jna:${libs.versions.jna.get()}@aar")

            // UniFFI 生成的 Android 绑定使用 @RequiresApi（AndroidSystemCleaner，API 34+）
            implementation(libs.androidx.annotation)
        }
    }
}

// Rust .so 注册：KMP 库插件的 android 目标不暴露 jniLibs DSL，
// 经 AndroidComponents 在变体上追加 jniLibs 目录（cargo-ndk 产出的 ABI 结构）。
// UniFFI 生成目录是 uniffiBindgen 的输出，而 ktlint 会把它当作扫描输入。
// 生成目录已在根 build.gradle.kts 的 ktlint filter 中排除，但 Gradle 仍需显式声明任务依赖，
// 否则并行构建时报「implicit dependency」校验失败。
tasks.matching { it.name.startsWith("runKtlintCheckOver") }.configureEach {
    dependsOn(uniffiBindgen)
}

androidComponents {
    onVariants { variant ->
        variant.sources.jniLibs?.addStaticSourceDirectory(
            layout.buildDirectory
                .dir("generated/rust/jniLibs")
                .get()
                .asFile
                .absolutePath,
        )
    }
}

// 生成物目录注册：commonMain 与 androidMain 分别对应 uniffi-kmp 的两个输出目录
kotlin.sourceSets.getByName("commonMain").kotlin.srcDir(
    layout.buildDirectory.dir("generated/uniffi-kmp/commonMain/kotlin"),
)

kotlin.sourceSets.getByName("androidMain").kotlin.srcDir(
    layout.buildDirectory.dir("generated/uniffi-kmp/androidMain/kotlin"),
)

kotlin.sourceSets.getByName("jvmMain").kotlin.srcDir(
    layout.buildDirectory.dir("generated/uniffi-kmp/jvmMain/kotlin"),
)
