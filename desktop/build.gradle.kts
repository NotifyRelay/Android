import org.gradle.api.tasks.PathSensitivity
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    // MSIX 打包：渲染图标、写清单、makeappx 打包并可选签名
    id("de.stefan-oltmann.gradle-msix-plugin") version "0.3.0"
}

kotlin {
    jvm {
        // Compose Desktop 需要 JVM 11+
        compilerOptions {
            // UniFFI 生成物以 expect/actual class 承载原生对象类型（官方 Beta 特性）
            freeCompilerArgs.add("-Xexpect-actual-classes")
        }
    }

    sourceSets {
        jvmMain.dependencies {
            implementation(project(":shared"))
            implementation(project(":domain"))
            implementation(project(":data"))
            implementation(project(":core"))
            implementation(project(":base"))
            implementation(project(":checkupdata"))
            // 叠加层扩展点契约（数据模型与能力接口，无实现）
            implementation(project(":overlay-api"))

            // 叠加层扩展点的 JSON 持久化（映射规则、余额历史）
            implementation(libs.kotlinx.serialization.json)
            // 超级岛公共 UI（含媒体浮窗 MediaIslandCompose）
            implementation(project(":superislandui"))

            // 原生托盘与菜单（ComposeNativeTray，独立版本线）
            implementation(libs.compose.native.tray)
            // 单实例、系统深色模式、开机自启与系统媒体中心
            implementation(libs.nucleus.core.runtime)
            implementation(libs.nucleus.darkmode.detector)
            implementation(libs.nucleus.autolaunch)
            implementation(libs.nucleus.media.control)

            // 与 :shared 一致的 UI 组件库（shared 侧为 implementation，不传递）
            implementation(libs.miuix.ui.kmp)
            implementation(libs.miuix.preference.kmp)
            implementation(libs.miuix.nav)
            implementation(libs.miuix.icons)

            implementation(compose.desktop.currentOs)
            implementation(libs.compose.multiplatform.runtime)
            implementation(libs.compose.multiplatform.foundation)
            implementation(libs.compose.multiplatform.ui)
            implementation(libs.compose.multiplatform.components.resources)
            implementation(libs.androidx.lifecycle.viewmodel.compose.kmp)
            implementation(libs.androidx.paging.compose)
            implementation(libs.androidx.paging.common)

            // Compose Desktop 需要 Main 调度器（Swing EDT）
            implementation(libs.kotlinx.coroutines.swing)

            // Win32 COM 封装：现代文件对话框（IFileOpenDialog）经 JNA 调用
            implementation(libs.jna.platform)

            // UniFFI 生成的电池库绑定经 JNA 加载动态库，内部使用 atomicfu 原子计数器
            implementation(libs.jna)
            implementation(libs.atomicfu)
        }

        jvmTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

// Rust 动态库（:core 的 hostRustBuild 产物）经 JNA 加载：
// 把其所在目录加入 jvm 运行与测试的库搜索路径。
val rustHostLibDir = rootProject.projectDir.resolve("nativecore/notify-relay-core/build/target/release")

// SMTC Rust 桥（子模块 desktop/smtc-rust）：JNI 动态库，供桌面端读取系统媒体会话。
// 与 notify-relay-core 的 hostRustBuild 同方式，只构建 host 目标（该库仅 Windows 有实际实现）。
val smtcRustDir = project.projectDir.resolve("smtc-rust")
val smtcRustBuild =
    tasks.register<Exec>("smtcRustBuild") {
        description = "构建 SMTC Rust JNI 库（本机 host 目标，供桌面端读取系统媒体会话）"
        group = "rust"
        doFirst {
            require(smtcRustDir.exists()) { "SMTC Rust 子模块未同步，请执行 git submodule update --init" }
        }
        inputs.dir(smtcRustDir.resolve("src"))
        inputs.file(smtcRustDir.resolve("Cargo.toml"))
        inputs.file(smtcRustDir.resolve("Cargo.lock"))
        // 只声明动态库为输出：target/release 下含 deps/build 等中间产物，
        // 声明整目录会让 Gradle 每次判定「输出被外部修改」而无法缓存
        outputs.file(smtcRustDir.resolve("target/release/smtc_jni.dll")).withPropertyName("smtcLib")
        outputs.file(smtcRustDir.resolve("target/release/notifyrelay-share-entry.exe")).withPropertyName("shareEntry")
        workingDir = smtcRustDir
        // crates.io 直连不可达，走 rsproxy 镜像（与本项目其他 Rust 构建一致）。
        // 镜像配置经环境变量 CARGO_NET_* 传入：命令行 --config 的引号会被 Gradle 剥掉。
        environment("CARGO_NET_OFFLINE", "false")
        environment("CARGO_REGISTRIES_CRATES_IO_PROTOCOL", "sparse")
        environment("CARGO_SOURCE_CRATES_IO_REPLACE_WITH", "rsproxy-sparse")
        environment("CARGO_SOURCE_RSPROXY_SPARSE_REGISTRY", "sparse+https://rsproxy.cn/index/")
        // cargo 默认 target 目录
        commandLine(
            "cargo",
            "build",
            "--release",
        )
    }

// 该库参与 :desktop 的编译与运行：先构建，再把产物目录并入库搜索路径。
tasks.named("compileKotlinJvm") { dependsOn(smtcRustBuild) }
val smtcLibDir = smtcRustDir.resolve("target/release")

// 设备电池 Rust 库（子模块 desktop/device-battery-lib）：C ABI 动态库，供桌面端枚举电池设备电量。
// 与 smtc-rust 同方式，只构建 host 目标（HID++ 实现仅 Windows 有实际后端）。
val deviceBatteryDir = project.projectDir.resolve("device-battery-lib")
val deviceBatteryBuild =
    tasks.register<Exec>("deviceBatteryBuild") {
        description = "构建设备电池 Rust 库（本机 host 目标，供桌面端枚举设备电量）"
        group = "rust"
        doFirst {
            require(deviceBatteryDir.exists()) { "设备电池 Rust 子模块未同步，请执行 git submodule update --init" }
        }
        inputs.dir(deviceBatteryDir.resolve("src"))
        inputs.dir(deviceBatteryDir.resolve("crates"))
        inputs.file(deviceBatteryDir.resolve("Cargo.toml"))
        inputs.file(deviceBatteryDir.resolve("Cargo.lock"))
        outputs.file(deviceBatteryDir.resolve("target/release/device_battery_lib.dll")).withPropertyName("batteryLib")
        workingDir = deviceBatteryDir
        // crates.io 直连不可达，走 rsproxy 镜像（与本项目其他 Rust 构建一致）。
        environment("CARGO_NET_OFFLINE", "false")
        environment("CARGO_REGISTRIES_CRATES_IO_PROTOCOL", "sparse")
        environment("CARGO_SOURCE_CRATES_IO_REPLACE_WITH", "rsproxy-sparse")
        environment("CARGO_SOURCE_RSPROXY_SPARSE_REGISTRY", "sparse+https://rsproxy.cn/index/")
        // cargo 默认 target 目录
        commandLine(
            "cargo",
            "build",
            "--release",
        )
    }

// 该库参与 :desktop 的编译与运行：先构建，再把产物目录并入库搜索路径。
tasks.named("compileKotlinJvm") { dependsOn(deviceBatteryBuild) }
val deviceBatteryLibDir = deviceBatteryDir.resolve("target/release")

// UniFFI 绑定生成：以 kotlin_multiplatform = true 的配置产出 jvmMain 目录结构，
// 生成物作为独立 Kotlin 源码目录参与 :desktop 编译，不进入版本库。
// 工具为 gobley-uniffi-bindgen，需先执行:
//   cargo install gobley-uniffi-bindgen --version 0.3.7 --locked
val batteryUniffiConfig = deviceBatteryDir.resolve("uniffi.toml")
val batteryUniffiOutDir =
    layout.buildDirectory
        .dir("generated/uniffi-battery")
        .get()
        .asFile

val uniffiBatteryBindgen =
    tasks.register<Exec>("uniffiBatteryBindgen") {
        description = "由电池库生成 UniFFI Kotlin 绑定（需 gobley-uniffi-bindgen）"
        group = "rust"
        dependsOn(deviceBatteryBuild)
        val hostLibFile = deviceBatteryLibDir.resolve("device_battery_lib.dll")
        inputs.file(batteryUniffiConfig)
        inputs.file(deviceBatteryDir.resolve("Cargo.lock"))
        // 动态库是真正的输入：Rust 侧导出面变化时其内容随之改变，
        // 未声明会导致本任务被判定 UP-TO-DATE 而沿用旧绑定。
        inputs.file(hostLibFile)
        outputs.dir(batteryUniffiOutDir)
        doFirst {
            require(hostLibFile.exists()) { "电池库产物缺失：$hostLibFile（请先执行 :desktop:deviceBatteryBuild）" }
            batteryUniffiOutDir.deleteRecursively()
            batteryUniffiOutDir.mkdirs()
        }
        commandLine(
            "gobley-uniffi-bindgen",
            "--library",
            hostLibFile.absolutePath,
            "--config",
            batteryUniffiConfig.absolutePath,
            "--out-dir",
            batteryUniffiOutDir.absolutePath,
        )
    }

tasks.named("compileKotlinJvm") { dependsOn(uniffiBatteryBindgen) }

// 生成目录是 ktlint 的扫描输入但不属于本模块源文件：显式声明依赖，
// 否则并行构建报 implicit dependency 校验失败。
tasks.matching { it.name.startsWith("runKtlintCheckOver") }.configureEach {
    dependsOn(uniffiBatteryBindgen)
}

// 生成物目录注册：commonMain 承载 expect 声明，jvmMain 承载 actual 实现
kotlin.sourceSets
    .getByName("commonMain")
    .kotlin
    .srcDir(batteryUniffiOutDir.resolve("commonMain/kotlin"))
kotlin.sourceSets
    .getByName("jvmMain")
    .kotlin
    .srcDir(batteryUniffiOutDir.resolve("jvmMain/kotlin"))

// ===== MSIX 应用镜像的原生库 =====
// 三个 Rust 动态库不随 jar 分发：复制进应用镜像的 app/resources，
// 启动参数再把 JNA 与 System.loadLibrary 的搜索路径指向该目录。
// 镜像只作为 createMsix 的输入产出，Windows 端不提供其他分发形式。
val distributableAppResources = layout.buildDirectory.dir("distributable/appResources")

val prepareDistributableNatives =
    tasks.register<Sync>("prepareDistributableNatives") {
        description = "把 Rust 动态库收集到可分发包的资源目录"
        group = "distribution"
        into(distributableAppResources.map { it.dir("common") })
        dependsOn(":core:hostRustBuild")
        dependsOn(smtcRustBuild)
        dependsOn(deviceBatteryBuild)
        from(rustHostLibDir) { include("*.dll") }
        // 共享入口可执行程序与 smtc 库同目录产出，随原生库一同进入应用镜像
        from(smtcLibDir) {
            include("*.dll")
            include("notifyrelay-share-entry.exe")
        }
        from(deviceBatteryLibDir) { include("*.dll") }
    }

// 只接 release 镜像：debug 镜像与 jpackage 安装器在本模块不产出
tasks
    .matching {
        it.name == "createReleaseDistributable" ||
            it.name == "suggestRuntimeModules" ||
            it.name == "prepareAppResources"
    }.configureEach { dependsOn(prepareDistributableNatives) }

// 打包任务把 appResourcesRootDir 当作输入目录，但该目录由 prepareDistributableNatives
// 在依赖链上游同步而来：Compose 插件的 up-to-date 判定只看目录快照，
// 原生库内容更新后仍会判为 UP-TO-DATE，导致镜像里保留旧 .so/.dll。
// 这里把「原生库文件本身」显式声明为打包任务的输入，内容一变即触发重新打包。
tasks
    .matching {
        it.name == "createReleaseDistributable" || it.name == "prepareAppResources"
    }.configureEach {
        inputs
            .files(
                fileTree(rustHostLibDir) { include("*.dll", "*.so", "*.dylib") },
                fileTree(smtcLibDir) { include("*.dll", "*.so", "*.dylib", "notifyrelay-share-entry.exe") },
                fileTree(deviceBatteryLibDir) { include("*.dll", "*.so", "*.dylib") },
            ).withPropertyName("nativeLibraries")
            // 按内容判定：文件名不变而内容更新（重新编译原生库）时必须重打包，
            // NAME_ONLY 会让镜像保留上一次的二进制
            .withPathSensitivity(PathSensitivity.RELATIVE)
    }

// 任务由 Compose 插件在 compose.desktop 配置块之后创建：此处只能延迟匹配
tasks.matching { it.name == "createReleaseDistributable" }.configureEach { dependsOn(generateIconIco) }

// ===== 应用图标 =====
// 图标源是矢量文件 src/jvmMain/resources/app_icon.svg：运行期按需要尺寸即时栅格化，
// 打包期由 IconTool 生成 Windows .ico，不维护多档位像素图。
val iconSvgFile = rootProject.projectDir.resolve("shared/src/commonMain/composeResources/drawable/app_icon.svg")
val iconIcoFile = layout.buildDirectory.file("icon.ico")
val jvmMainCompilation = kotlin.jvm().compilations.getByName("main")

val generateIconIco =
    tasks.register<JavaExec>("generateIconIco") {
        description = "由矢量图标生成 Windows 图标文件"
        group = "build"
        dependsOn("jvmJar")
        classpath = jvmMainCompilation.output.allOutputs + jvmMainCompilation.runtimeDependencyFiles
        mainClass.set("notifyrelay.desktop.tool.IconTool")
        inputs.file(iconSvgFile)
        outputs.file(iconIcoFile)
        doFirst {
            args(iconSvgFile.absolutePath, iconIcoFile.get().asFile.absolutePath)
        }
    }

// ===== MSIX 分发 =====
// 打包与签名由 de.stefan-oltmann.gradle-msix-plugin 完成，清单模板额外声明共享目标与启动任务。
// 签名参数：本地用固定测试证书，CI/发布用 -PmsixPfx / -PmsixPassword 覆盖。
val msixPfx: String =
    (project.findProperty("msixPfx") as String?)
        ?: "C:/Users/Public/NotifyRelay/NotifyRelayTest.pfx"
val msixPassword: String = (project.findProperty("msixPassword") as String?) ?: "NotifyRelayTest"
// MSIX 版本为四段且每段不超过 65535：前三段取自 versionName，第四段固定为 0。
val msixVersion: String by lazy {
    val props = Properties()
    rootProject.file("version.properties").inputStream().use { props.load(it) }
    val parts =
        props
            .getProperty("versionName", "1.0.0")
            .split(".")
            .mapNotNull { it.toIntOrNull() }
            .take(3)
    (parts + List(3 - parts.size) { 0 }).joinToString(".") { it.coerceIn(0, 65535).toString() } + ".0"
}

msix {
    packageName.set("NotifyRelay")
    // MSIX 图标源：带底色与文字的矢量图；.ico 与窗口图标用 app_icon.svg
    svgIcon.set(
        layout.projectDirectory.file(
            "../shared/src/commonMain/composeResources/drawable/app_icon_tile.svg",
        ),
    )
    // 证书在仓库外；缺失时跳过签名
    File(msixPfx).takeIf { it.isFile }?.let { pfx ->
        signingPfx.set(pfx)
        signingPassword.set(msixPassword)
    }
    manifest {
        templateFile.set(layout.projectDirectory.file("msix/AppxManifest.template.xml"))
        identityName.set("NotifyRelay.Desktop")
        publisher.set("CN=NotifyRelay")
        // 安装用 Add-AppxPackage -ForceUpdateFromAnyVersion 覆盖同标识包
        version.set(msixVersion)
        processorArchitecture.set("x64")
        displayName.set("NotifyRelay")
        publisherDisplayName.set("NotifyRelay")
        description.set("跨设备通知与文件同步")
        backgroundColor.set("transparent")
        // 共享面板激活的是清单里的 Executable：由它读取激活参数再拉起主程序
        appExecutable.set("app\\resources\\notifyrelay-share-entry.exe")
        appId.set("NotifyRelay")
        targetDeviceFamilyName.set("Windows.Desktop")
        targetDeviceFamilyMinVersion.set("10.0.19041.0")
        targetDeviceFamilyMaxVersionTested.set("10.0.26100.0")
        languages.set(listOf("zh-CN", "en-US"))
    }
}

// ===== 部署 =====
// 同标识同版本的包会被 Add-AppxPackage 拒绝（0x80073CFB），而版本号取自 version.properties
// 的前三段、开发期不会每次都改，因此部署一律先卸载再安装。
//
// 只在 Windows 上成立：Linux CI 上既没有 pwsh 也没有 PowerShell 部署命令，
// 任务因此改为「非 Windows 直接跳过」，而不是调用外部脚本。
val deployMsix =
    tasks.register("deployMsix") {
        description = "构建并安装 MSIX：先卸载同标识旧包，再安装新包（非 Windows 跳过）"
        group = "distribution"
        dependsOn("createMsix")
        val msixFile = layout.buildDirectory.file("NotifyRelay.msix")
        // 安装是外部副作用，不参与增量判定
        outputs.upToDateWhen { false }
        doLast {
            if (!System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)) {
                logger.lifecycle("deployMsix: 仅 Windows 支持，已跳过")
                return@doLast
            }
            val msix = msixFile.get().asFile
            require(msix.isFile) { "MSIX 产物缺失：" + msix.absolutePath }
            // 运行中的进程会占用应用镜像里的原生库，卸载前先停掉
            runProcess(listOf("taskkill", "/IM", "NotifyRelay.exe", "/F"), ignoreFailure = true)
            // 卸载同标识旧包；未安装时 PowerShell 的管道为空，不产生动作
            runProcess(
                listOf(
                    "powershell",
                    "-NoProfile",
                    "-Command",
                    uninstallCommand,
                ),
                ignoreFailure = true,
            )
            // 卸载是异步完成的，紧接着安装会撞上「正在更新」错误
            Thread.sleep(1200)
            runProcess(listOf("powershell", "-NoProfile", "-Command", "Add-AppxPackage -Path '" + msix.absolutePath + "'"))
            logger.lifecycle("deployMsix: 已安装 " + msix.absolutePath)
        }
    }

/**
 * 卸载同标识包的 PowerShell 命令。
 *
 * 只用不带变量的命令形式：Gradle 的 Kotlin 脚本模板会吞掉字面 `$`，
 * 而 `Get-AppxPackage` 的输出对象可直接作为参数传给 `Remove-AppxPackage`。
 */
val uninstallCommand: String =
    "Get-AppxPackage -Name 'NotifyRelay.Desktop' | Remove-AppxPackage -ErrorAction SilentlyContinue"

/** 执行一条外部命令；[ignoreFailure] 为 true 时忽略非零退出码。 */
fun runProcess(
    command: List<String>,
    ignoreFailure: Boolean = false,
) {
    val process =
        ProcessBuilder(command)
            .redirectErrorStream(true)
            .start()
    val output = process.inputStream.bufferedReader().readText()
    val code = process.waitFor()
    if (output.isNotBlank()) logger.lifecycle(output.trim())
    if (code != 0 && !ignoreFailure) {
        throw GradleException("命令失败（退出码 " + code + "）：" + command.joinToString(" "))
    }
}

// 原生库经 System.loadLibrary 载入，JDK 24+ 默认对未具名模块的原生访问告警；
// 显式放行以消除 "A restricted method in java.lang.System has been called" 警告。
val nativeAccessArgs = listOf("--enable-native-access=ALL-UNNAMED")

// 全部原生库产物目录：JNA 与 System.loadLibrary 各自按名字查找，故都要在搜索路径上。
val nativeLibPath =
    listOf(rustHostLibDir, smtcLibDir, deviceBatteryLibDir)
        .joinToString(File.pathSeparator) { it.absolutePath }

tasks.withType<JavaExec>().configureEach {
    // JNA 优先读 jna.library.path；java.library.path 对 Native.register 不生效
    systemProperty("jna.library.path", nativeLibPath)
    systemProperty("java.library.path", nativeLibPath)
    jvmArgs(nativeAccessArgs)
    // 控制台输出编码：中文 Windows 默认按 GBK 编码 stdout/stderr，捕获端（Gradle/IDE）按 UTF-8 解码会乱码。
    // JDK 18+ 起 file.encoding 不再决定控制台编码，需显式指定 stdout.encoding / stderr.encoding。
    systemProperty("stdout.encoding", "UTF-8")
    systemProperty("stderr.encoding", "UTF-8")
}

tasks.withType<Test>().configureEach {
    systemProperty("jna.library.path", nativeLibPath)
    systemProperty("java.library.path", nativeLibPath)
    systemProperty("stdout.encoding", "UTF-8")
    systemProperty("stderr.encoding", "UTF-8")
    jvmArgs(nativeAccessArgs)
}

compose.desktop {
    application {
        mainClass = "notifyrelay.desktop.MainKt"
        // release 分发是 MSIX 的输入；Compose 自带的 ProGuard 规则与当前依赖版本不匹配
        // （报 Compose 类成员缺失），会挡住打包。桌面端不做混淆，release 直接沿用未处理产物。
        buildTypes.release.proguard {
            isEnabled.set(false)
        }
        // 打包产物同样需要放行原生访问；库搜索路径指向随包分发的资源目录（$APPDIR 由启动器替换）
        jvmArgs += nativeAccessArgs
        jvmArgs +=
            listOf(
                "-Dstdout.encoding=UTF-8",
                "-Dstderr.encoding=UTF-8",
            )
        nativeDistributions {
            // Windows 端只以 MSIX 分发：不产出任何 jpackage 安装器。
            // AppImage 是「应用目录」本身，也是 createReleaseDistributable 的产物格式，
            // 作为 createMsix 的输入存在，不作为对外分发形式。
            targetFormats(TargetFormat.AppImage)
            packageName = "NotifyRelay"
            packageVersion = "1.0.0"
            appResourcesRootDir.set(distributableAppResources)
            // 余额轮询使用 java.net.http.HttpClient：该模块不在 jpackage 默认模块集内，
            // 未声明时运行期报 NoClassDefFoundError（打包运行才会暴露，编译期无感）
            modules("java.net.http")
            windows {
                // 不显示控制台窗口：直接运行 exe 时无额外黑窗
                console = false
                iconFile.set(iconIcoFile)
            }
        }
    }
}
