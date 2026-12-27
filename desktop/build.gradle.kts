import org.gradle.api.tasks.PathSensitivity
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.io.File
import java.util.Properties
import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    // MSIX 打包：渲染图标、写清单、makeappx 打包并可选签名
    alias(libs.plugins.gradle.msix)
    // 开源许可：构建期扫描桌面端依赖，生成 aboutlibraries.json
    alias(libs.plugins.aboutlibraries)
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
            implementation(libs.miuix.icons.symbol)
            // 桌面窗口与标题栏：MiuixWindow / MiuixCaptionBar / WindowDraggableArea
            implementation(libs.miuix.window)

            implementation(compose.desktop.currentOs)
            // 托盘图标以 DrawableResource 声明，需要 components-resources 的类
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
val rustHostLibDir = rootProject.projectDir.resolve("core/notify-relay-core/build/target/release")

// WinBridge（子模块 desktop/winbridge）：Windows 原生实现，经 UniFFI 向桌面端提供媒体会话、
// 本机通知、系统声音采集与共享目标入口。
// 与 notify-relay-core 的 hostRustBuild 同方式，只构建 host 目标（该库仅 Windows 有实际实现）。
val winbridgeDir = project.projectDir.resolve("winbridge")
val winbridgeBuild =
    tasks.register<Exec>("winbridgeBuild") {
        description = "构建 WinBridge 库（本机 host 目标，供桌面端读取系统媒体会话、本机通知与系统声音）"
        group = "rust"
        doFirst {
            require(winbridgeDir.exists()) { "WinBridge 子模块未同步，请执行 git submodule update --init" }
        }
        inputs.dir(winbridgeDir.resolve("src"))
        inputs.file(winbridgeDir.resolve("Cargo.toml"))
        inputs.file(winbridgeDir.resolve("Cargo.lock"))
        // 只声明动态库为输出：target/release 下含 deps/build 等中间产物，
        // 声明整目录会让 Gradle 每次判定「输出被外部修改」而无法缓存
        outputs.file(winbridgeDir.resolve("target/release/winbridge.dll")).withPropertyName("winbridgeLib")
        outputs.file(winbridgeDir.resolve("target/release/notifyrelay-share-entry.exe")).withPropertyName("shareEntry")
        workingDir = winbridgeDir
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
tasks.named("compileKotlinJvm") { dependsOn(winbridgeBuild) }
val winbridgeLibDir = winbridgeDir.resolve("target/release")

// 设备电池 Rust 库（子模块 desktop/device-battery-lib）：C ABI 动态库，供桌面端枚举电池设备电量。
// 与 winbridge 同方式，只构建 host 目标（HID++ 实现仅 Windows 有实际后端）。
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

// WinBridge 绑定生成：与电池库同一条链路，产出 jvmMain 目录结构，
// 生成物作为独立 Kotlin 源码目录参与 :desktop 编译，不进入版本库。
val winbridgeUniffiConfig = winbridgeDir.resolve("uniffi.toml")
val winbridgeUniffiOutDir =
    layout.buildDirectory
        .dir("generated/uniffi-winbridge")
        .get()
        .asFile

val uniffiWinbridgeBindgen =
    tasks.register<Exec>("uniffiWinbridgeBindgen") {
        description = "由 WinBridge 生成 UniFFI Kotlin 绑定（需 gobley-uniffi-bindgen）"
        group = "rust"
        dependsOn(winbridgeBuild)
        val hostLibFile = winbridgeLibDir.resolve("winbridge.dll")
        inputs.file(winbridgeUniffiConfig)
        inputs.file(winbridgeDir.resolve("Cargo.lock"))
        // 动态库是真正的输入：Rust 侧导出面变化时其内容随之改变，
        // 未声明会导致本任务被判定 UP-TO-DATE 而沿用旧绑定。
        inputs.file(hostLibFile)
        outputs.dir(winbridgeUniffiOutDir)
        doFirst {
            require(hostLibFile.exists()) { "WinBridge 产物缺失：$hostLibFile（请先执行 :desktop:winbridgeBuild）" }
            winbridgeUniffiOutDir.deleteRecursively()
            winbridgeUniffiOutDir.mkdirs()
        }
        commandLine(
            "gobley-uniffi-bindgen",
            "--library",
            "--config",
            winbridgeUniffiConfig.absolutePath,
            "--out-dir",
            winbridgeUniffiOutDir.absolutePath,
            hostLibFile.absolutePath,
        )
    }

tasks.named("compileKotlinJvm") { dependsOn(uniffiWinbridgeBindgen) }
tasks.matching { it.name.startsWith("runKtlintCheckOver") }.configureEach {
    dependsOn(uniffiWinbridgeBindgen)
}

kotlin.sourceSets
    .getByName("commonMain")
    .kotlin
    .srcDir(winbridgeUniffiOutDir.resolve("commonMain/kotlin"))
kotlin.sourceSets
    .getByName("jvmMain")
    .kotlin
    .srcDir(winbridgeUniffiOutDir.resolve("jvmMain/kotlin"))

// ===== 开源许可数据 =====
// 桌面端依赖集合与 Android 不同，因此单独扫描、单独生成一份 aboutlibraries.json，
// 避免一端出现另一端并不包含的声明。生成物作为 classpath 资源进入 jar，
// 运行时经 GuideResources 的 raw 资源通道读取，与 Android 侧同一套解析与界面。
//
// 关闭远程抓取：许可证只保留 spdxId 与链接，点击时用浏览器打开，构建不依赖 spdx.org。
val licenseJsonDir = layout.buildDirectory.dir("generated/aboutLibraries/jvmMain/resources")

aboutLibraries {
    // 离线模式：不访问 spdx.org 与 GitHub API 拉取许可全文，产物只带标识与链接
    offlineMode.set(true)
    collect {
        fetchRemoteLicense.set(false)
        fetchRemoteFunding.set(false)
        includePlatform.set(false)
    }
    export {
        // 输出路径由下方 exportLibraryDefinitionsJvm 显式指定到 resources 目录
        excludeFields.set(setOf("generated", "developers", "organization", "scm", "funding", "content"))
    }
}

// KMP 的 jvm 目标对应 exportLibraryDefinitionsJvm；把它的产物放进 jvmMain 的资源目录，
// 使其随 jar 分发，运行时按类路径资源名 "aboutlibraries.json" 读取。
val exportJvmLibraryDefinitions =
    tasks.register<Copy>("exportJvmLibraryDefinitions") {
        description = "把桌面端的许可数据放入 jvmMain 资源目录"
        group = "build"
        dependsOn("exportLibraryDefinitionsJvm")
        from(layout.buildDirectory.file("generated/aboutLibraries/aboutlibraries.json"))
        into(licenseJsonDir)
    }

kotlin.sourceSets
    .getByName("jvmMain")
    .resources
    .srcDir(licenseJsonDir)

tasks.named("jvmProcessResources") {
    dependsOn(exportJvmLibraryDefinitions)
}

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
        dependsOn(winbridgeBuild)
        dependsOn(deviceBatteryBuild)
        from(rustHostLibDir) { include("*.dll") }
        // 共享入口可执行程序与 WinBridge 库同目录产出，随原生库一同进入应用镜像
        from(winbridgeLibDir) {
            include("*.dll")
            include("notifyrelay-share-entry.exe")
        }
        from(deviceBatteryLibDir) { include("*.dll") }
    }

// 只接 release 镜像：debug 镜像与 jpackage 安装器在本模块不产出
tasks
    .matching {
        it.name.startsWith("createReleaseDistributable") ||
            it.name == "suggestRuntimeModules" ||
            it.name == "prepareAppResources"
    }.configureEach { dependsOn(prepareDistributableNatives) }

// 打包任务把 appResourcesRootDir 当作输入目录，但该目录由 prepareDistributableNatives
// 在依赖链上游同步而来：Compose 插件的 up-to-date 判定只看目录快照，
// 原生库内容更新后仍会判为 UP-TO-DATE，导致镜像里保留旧 .so/.dll。
// 这里把「原生库文件本身」显式声明为打包任务的输入，内容一变即触发重新打包。
tasks
    .matching {
        it.name.startsWith("createReleaseDistributable") || it.name == "prepareAppResources"
    }.configureEach {
        inputs
            .files(
                fileTree(rustHostLibDir) { include("*.dll", "*.so", "*.dylib") },
                fileTree(winbridgeLibDir) { include("*.dll", "*.so", "*.dylib", "notifyrelay-share-entry.exe") },
                fileTree(deviceBatteryLibDir) { include("*.dll", "*.so", "*.dylib") },
            ).withPropertyName("nativeLibraries")
            // 按内容判定：文件名不变而内容更新（重新编译原生库）时必须重打包，
            // NAME_ONLY 会让镜像保留上一次的二进制
            .withPathSensitivity(PathSensitivity.RELATIVE)
    }

// ===== 应用图标 =====
// 图标源是矢量文件 src/jvmMain/resources/app_icon.svg：运行期按需要尺寸即时栅格化，
// 打包期由 IconTool 生成 Windows .ico，不维护多档位像素图。
//
// 图标是 jpackage 任务的输入文件，必须在打包前生成：Compose 插件把 iconFile 收进
// jpackageArgs，provider 携带的依赖不会保留下来，因此对实现任务显式挂接。
val iconSvgFile = rootProject.projectDir.resolve("shared/src/commonMain/composeResources/drawable/app_icon.svg")
val iconIcoFile = layout.buildDirectory.file("icon.ico")
val jvmMainCompilation = kotlin.jvm().compilations.getByName("main")

val generateIconIco =
    tasks.register<JavaExec>("generateIconIco") {
        description = "由矢量图标生成 Windows 图标文件"
        group = "build"
        dependsOn("jvmJar")
        classpath = jvmMainCompilation.output.allOutputs + jvmMainCompilation.runtimeDependencyFiles
        mainClass.set("com.xzyht.notifyrelay.desktop.tool.IconTool")
        inputs.file(iconSvgFile)
        outputs.file(iconIcoFile)
        doFirst {
            args(iconSvgFile.absolutePath, iconIcoFile.get().asFile.absolutePath)
        }
    }

// 打包任务由插件在 compose.desktop 配置块之后创建，且实际执行的是 ...Impl 实现任务
tasks.matching { it.name.startsWith("createReleaseDistributable") }.configureEach { dependsOn(generateIconIco) }

// ===== MSIX 签名证书派生 =====
// 证书与清单 Publisher 同源：先由 Android 签名私钥派生证书，再读回它的 Subject 写入清单。
// signtool 要求两者逐字节一致，字段顺序与缩写都以读回结果为准；
// Publisher 绑定派生任务的输出文件，缺少派生结果时打包直接失败，不回退到手写值。

/** 派生出的签名证书，同时作为打包的签名输入。 */
val msixSigningPfx = layout.buildDirectory.file("msix-signing.pfx")

/** 派生证书 Subject 的回写位置，清单 Publisher 取自此处。 */
val msixPublisherFile = layout.buildDirectory.file("msix-publisher.txt")

/** 派生证书的公钥部分（DER 编码），随发行包发布供安装前导入受信任根。 */
val msixSigningCer = layout.buildDirectory.file("msix-signing.cer")

/** 派生证书的口令。 */
val msixSigningPassword = "NotifyRelayMsix"

/**
 * 待签证书的 Subject 字段表，每行一个 `name=value`。
 *
 * 取自 Android 签名密钥库中该别名证书的持有者信息：两端对外身份同一份来源，
 * 不另写一份 DN。MSIX 的 Publisher 按 DN 语法校验，值里不能出现 `/ # + , " < > ;`，
 * 故这些字符换成连字符（`github/xzy-nine` → `github-xzy-nine`）。
 */
fun signingSubjectFields(): List<String> {
    val keystore = signingKeystore ?: error("未找到 Android 签名密钥库")
    val owner =
        runProcess(
            listOf(
                findTool("keytool"),
                "-J-Duser.language=en",
                "-list",
                "-v",
                "-keystore",
                keystore,
                "-storepass",
                signingValue("STORE_PASSWORD"),
                "-alias",
                signingValue("KEY_ALIAS"),
            ),
        ).lineSequence()
            .firstOrNull { it.startsWith("Owner:") }
            ?.substringAfter("Owner:")
            ?.trim()
            ?: error("密钥库证书缺少 Owner 信息")
    return owner
        .split(",")
        .map { it.trim().replace("/", "-").replace("#", "-") }
        .filter { it.contains('=') }
}

/** 证书序列号：固定值，使同一密钥库每次派生出同一张证书；openssl 以 `0x` 前缀表示十六进制。 */
val msixCertSerial: String = "0x4E6F7469667952656C6179"

/** 证书生效时间（UTC），固定值。 */
val msixCertNotBefore: String = "20250101000000Z"

/** 证书失效时间（UTC），固定值。 */
val msixCertNotAfter: String = "20501231235959Z"

val deriveMsixSigningCert =
    tasks.register("deriveMsixSigningCert") {
        description = "由 Android 签名私钥派生 MSIX 签名证书并回读 Publisher"
        group = "distribution"
        val pfxFile = msixSigningPfx
        val publisherFile = msixPublisherFile
        val password = msixSigningPassword
        inputs.property("subjectFromKeystore", true)
        inputs.property("password", password)
        // 取 Provider：配置阶段不解析密钥库，缺签名材料的构建（如仅编译、Lint）不受影响
        inputs.property("keystore", providers.provider { signingKeystore.orEmpty() })
        inputs.property("alias", providers.provider { signingValue("KEY_ALIAS") })
        outputs.file(pfxFile)
        outputs.file(publisherFile)
        outputs.file(msixSigningCer)
        doLast {
            val keytool = findTool("keytool")
            val openssl = findTool("openssl")
            val subjectFields = signingSubjectFields()
            val work = pfxFile.get().asFile.parentFile
            work.mkdirs()
            val keyPem = File(work, "msix-key.pem")
            val certPem = File(work, "msix-cert.pem")
            val configFile = File(work, "msix-req.cnf")
            val intermediate = File(work, "msix-intermediate.p12")

            runProcess(
                listOf(
                    keytool,
                    "-importkeystore",
                    "-srckeystore",
                    signingKeystore ?: error("未找到 Android 签名密钥库"),
                    "-srcstoretype",
                    "PKCS12",
                    "-srcstorepass",
                    signingValue("STORE_PASSWORD"),
                    "-srcalias",
                    signingValue("KEY_ALIAS"),
                    "-srckeypass",
                    signingValue("KEY_PASSWORD"),
                    "-destkeystore",
                    intermediate.absolutePath,
                    "-deststoretype",
                    "PKCS12",
                    "-deststorepass",
                    password,
                    "-destkeypass",
                    password,
                    "-destalias",
                    signingValue("KEY_ALIAS"),
                    "-noprompt",
                ),
            )
            runProcess(
                listOf(
                    openssl,
                    "pkcs12",
                    "-in",
                    intermediate.absolutePath,
                    "-nocerts",
                    "-nodes",
                    "-passin",
                    "pass:" + password,
                    "-out",
                    keyPem.absolutePath,
                ),
            )

            configFile.writeText(opensslReqConfig(subjectFields))
            // 序列号与有效期固定：openssl 默认取随机序列号与当前时间，会让同一密钥库
            // 每次派生出不同指纹的证书，已导入信任存储的旧证书随之失效。
            // 固定这两项后，派生结果只由密钥库内容决定。
            runProcess(
                listOf(
                    openssl,
                    "req",
                    "-x509",
                    "-new",
                    "-key",
                    keyPem.absolutePath,
                    "-sha256",
                    "-set_serial",
                    msixCertSerial,
                    "-not_before",
                    msixCertNotBefore,
                    "-not_after",
                    msixCertNotAfter,
                    "-config",
                    configFile.absolutePath,
                    "-out",
                    certPem.absolutePath,
                ),
            )
            runProcess(
                listOf(
                    openssl,
                    "pkcs12",
                    "-export",
                    "-inkey",
                    keyPem.absolutePath,
                    "-in",
                    certPem.absolutePath,
                    "-out",
                    pfxFile.get().asFile.absolutePath,
                    "-passout",
                    "pass:" + password,
                ),
            )

            // 读回证书的实际 Subject：字段顺序由 openssl 编码决定，Publisher 照它写
            val subject =
                runProcess(
                    listOf(openssl, "x509", "-in", certPem.absolutePath, "-noout", "-subject", "-nameopt", "RFC2253"),
                ).substringAfter("subject=").trim()
            publisherFile.get().asFile.writeText(subject)
            // 公钥部分是 DER 编码：Windows 双击即可导入受信任根，不含私钥
            runProcess(
                listOf(openssl, "x509", "-in", certPem.absolutePath, "-outform", "DER", "-out", msixSigningCer.get().asFile.absolutePath),
            )

            keyPem.delete()
            intermediate.delete()
            logger.lifecycle("MSIX 签名证书已派生，Publisher=" + subject)
        }
    }

// 证书与 Publisher 都是打包的输入；插件的 signingPfxFile 为 @InputFile，
// Gradle 在执行 createMsix 前会校验其存在，故必须在任务图里排到派生之后
tasks.matching { it.name == "createMsix" || it.name == "createAppxManifest" }.configureEach {
    dependsOn(deriveMsixSigningCert)
}

/**
 * 把证书 Subject 的 `ST=` 换成 MSIX 的 `S=`。
 *
 * openssl 用 `ST` 表示省/州，MSIX 的 Publisher 正则只接受 `S`。
 */
fun toMsixPublisher(subject: String): String =
    subject.split(",").joinToString(", ") { field ->
        val trimmed = field.trim()
        if (trimmed.startsWith("ST=")) "S=" + trimmed.removePrefix("ST=") else trimmed
    }

/**
 * 生成 openssl 的证书请求配置。
 *
 * @param subjectFields 每行一个 `name=value` 的 Subject 字段表
 */
fun opensslReqConfig(subjectFields: List<String>): String =
    buildString {
        appendLine("[req]")
        appendLine("distinguished_name = dn")
        appendLine("x509_extensions = v3")
        appendLine("prompt = no")
        appendLine()
        appendLine("[dn]")
        subjectFields.forEach { appendLine(it) }
        appendLine()
        appendLine("[v3]")
        appendLine("basicConstraints = critical,CA:FALSE")
        appendLine("subjectKeyIdentifier = hash")
        appendLine("keyUsage = critical,digitalSignature")
        appendLine("extendedKeyUsage = codeSigning")
    }

/** 仓库根的 `local.properties`。 */
val localProperties: Properties by lazy {
    Properties().apply {
        rootProject
            .file("local.properties")
            .takeIf { it.isFile }
            ?.inputStream()
            ?.use { load(it) }
    }
}

/**
 * Android 签名密钥库路径：`KEYSTORE_PATH` 环境变量优先，其次 `local.properties`。
 *
 * 配置值可以是密钥库文件，也可以是存放 `PublicHub` 的目录。
 */
val signingKeystore: String? by lazy {
    val configured =
        System.getenv("KEYSTORE_PATH")?.takeIf { it.isNotBlank() }
            ?: localProperties.getProperty("KEYSTORE_PATH")?.takeIf { it.isNotBlank() }
    configured?.let { path ->
        val file = File(path)
        val resolved =
            if (file.isDirectory) {
                file
                    .listFiles()
                    ?.firstOrNull { it.isFile && (it.name == "PublicHub.jks" || it.name == "PublicHub") }
            } else {
                file
            }
        (resolved ?: file).absolutePath
    }
}

/** 与密钥库同目录的 `signing.local.properties`。 */
val signingLocalProperties: Properties by lazy {
    val file = signingKeystore?.let { File(it).parentFile }?.resolve("signing.local.properties")
    Properties().apply {
        file?.takeIf { it.isFile }?.inputStream()?.use { load(it) }
    }
}

/**
 * 密钥库口令、私钥口令与别名：环境变量优先，其次 `signing.local.properties`。
 *
 * @param key 环境变量名，同时是属性键名
 */
fun signingValue(key: String): String =
    System.getenv(key)?.takeIf { it.isNotBlank() }
        ?: signingLocalProperties.getProperty(key)
        ?: error("缺少 " + key)

/** 解析外部工具路径；openssl 优先取 Git for Windows 自带的那份。 */
fun findTool(name: String): String {
    val windows = System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)
    if (windows && name == "openssl") {
        listOf("C:/Program Files/Git/usr/bin/openssl.exe", "C:/Program Files (x86)/Git/usr/bin/openssl.exe")
            .firstOrNull { File(it).isFile }
            ?.let { return it }
    }
    return name + if (windows) ".exe" else ""
}

// ===== MSIX 分发 =====
// 打包与签名由 de.stefan-oltmann.gradle-msix-plugin 完成，清单模板额外声明共享目标与启动任务。
// MSIX 版本为四段且每段不超过 65535：前三段取自 versionName，第四段是修订号。
// 构建前读取已有桌面端安装包：前三段与本次相同时修订号加 1，否则（含安装包不存在）从 0 开始。
// 严格递增的版本让 Add-AppxPackage 按升级安装，本地部署不再先卸载旧包。

/** 读取已有 MSIX 清单的四段版本号；文件不存在返回 null。 */
fun readMsixVersion(file: File): List<Int>? {
    if (!file.isFile) return null
    val manifest =
        ZipFile(file).use { zip ->
            val entry = zip.getEntry("AppxManifest.xml") ?: error("MSIX 缺少 AppxManifest.xml：" + file.absolutePath)
            zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }
    val identity = Regex("<Identity\\b[^>]*>").find(manifest)?.value ?: error("MSIX 清单缺少 Identity：" + file.absolutePath)
    val versionText =
        Regex("\\bVersion\\s*=\\s*\"([^\"]+)\"").find(identity)?.groupValues?.get(1)
            ?: error("MSIX 清单 Identity 缺少 Version：" + file.absolutePath)
    val parts = versionText.split(".").map { it.toIntOrNull() ?: error("MSIX 版本段不是整数：" + versionText) }
    require(parts.size == 4 && parts.all { it in 0..65535 }) { "MSIX 版本不是四段 0–65535：" + versionText }
    return parts
}

val msixVersion: String by lazy {
    val props = Properties()
    rootProject.file("version.properties").inputStream().use { props.load(it) }
    val parts =
        props
            .getProperty("versionName", "1.0.0")
            .split(".")
            .mapNotNull { it.toIntOrNull() }
            .take(3)
    val baseParts = (parts + List(3 - parts.size) { 0 }).map { it.coerceIn(0, 65535) }
    val existing =
        layout
            .buildDirectory
            .file("NotifyRelay.msix")
            .get()
            .asFile
    val previousParts = readMsixVersion(existing)
    val revision =
        if (previousParts != null && previousParts.take(3) == baseParts) {
            check(previousParts[3] < 65535) {
                "已有 MSIX 的 Revision 为 65535，无法为 " + baseParts.joinToString(".") + " 生成更高版本；请提升 versionName"
            }
            previousParts[3] + 1
        } else {
            0
        }
    (baseParts + revision).joinToString(".")
}

msix {
    packageName.set("NotifyRelay")
    // MSIX 图标源：带底色与文字的矢量图；.ico 与窗口图标用 app_icon.svg
    svgIcon.set(
        layout.projectDirectory.file(
            "../shared/src/commonMain/composeResources/drawable/app_icon_tile.svg",
        ),
    )
    // 证书由 deriveMsixSigningCert 在打包前派生
    signingPfx.set(msixSigningPfx)
    signingPassword.set(msixSigningPassword)
    manifest {
        templateFile.set(layout.projectDirectory.file("msix/AppxManifest.template.xml"))
        identityName.set("NotifyRelay.Desktop")
        // Publisher 与签名证书 Subject 必须逐字节一致：取派生任务回读的结果
        publisher.set(providers.fileContents(msixPublisherFile).asText.map { toMsixPublisher(it.trim()) })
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
// 每次构建的 MSIX 版本号高于已有安装包，Add-AppxPackage 按升级安装，不卸载旧包，
// 应用数据、开机自启配置与系统权限得以保留。
//
// 只在 Windows 上成立：Linux CI 上既没有 pwsh 也没有 PowerShell 部署命令，
// 非 Windows 平台直接跳过，不调用外部脚本。
val deployMsix =
    tasks.register("deployMsix") {
        description = "构建并直接安装 MSIX：以更高版本升级旧包，不卸载（非 Windows 跳过）"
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
            // 包进程仍占用镜像资源时部署会以 0x80073D02 失败；
            // 由部署服务关闭目标包的应用进程，再按升级安装。
            runProcess(
                listOf(
                    "powershell",
                    "-NoProfile",
                    "-Command",
                    "Add-AppxPackage -Path '" + msix.absolutePath + "' -ForceTargetApplicationShutdown",
                ),
            )
            logger.lifecycle("deployMsix: 已安装 " + msix.absolutePath)
        }
    }

/** 执行一条外部命令并返回标准输出；[ignoreFailure] 为 true 时忽略非零退出码。 */
fun runProcess(
    command: List<String>,
    ignoreFailure: Boolean = false,
): String {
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
    return output
}

// 原生库经 System.loadLibrary 载入，JDK 24+ 默认对未具名模块的原生访问告警；
// 显式放行以消除 "A restricted method in java.lang.System has been called" 警告。
val nativeAccessArgs = listOf("--enable-native-access=ALL-UNNAMED")

// 全部原生库产物目录：JNA 与 System.loadLibrary 各自按名字查找，故都要在搜索路径上。
val nativeLibPath =
    listOf(rustHostLibDir, winbridgeLibDir, deviceBatteryLibDir)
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
    // 超级岛预览工具的数据源路径：命令行 -DislandJson=<json 路径> 传入，未给时不设该属性
    providers
        .systemProperty("islandJson")
        .orNull
        ?.takeIf { it.isNotBlank() }
        ?.let { systemProperty("islandJson", it) }
    systemProperty("stdout.encoding", "UTF-8")
    systemProperty("stderr.encoding", "UTF-8")
    jvmArgs(nativeAccessArgs)
}

compose.desktop {
    application {
        mainClass = "com.xzyht.notifyrelay.desktop.MainKt"
        // release 分发是 MSIX 的输入；Compose 自带的 ProGuard 规则与当前依赖版本不匹配
        // （报 Compose 类成员缺失），会挡住打包。桌面端不做混淆，release 直接沿用未处理产物。
        buildTypes.release.proguard {
            isEnabled.set(false)
        }
        // 打包产物同样需要放行原生访问；库搜索路径指向随包分发的资源目录（$APPDIR 由启动器替换）。
        // JNA 的 Native.register 只读 jna.library.path，不读 java.library.path，因此两个都要给：
        // 原生库由 prepareDistributableNatives 落在 resources/ 下，缺这一项时只有打包产物在启动期崩溃。
        jvmArgs += nativeAccessArgs
        jvmArgs +=
            listOf(
                "-Dstdout.encoding=UTF-8",
                "-Dstderr.encoding=UTF-8",
                "-Djna.library.path=\$APPDIR/resources",
                "-Djava.library.path=\$APPDIR/resources",
            )
        nativeDistributions {
            // Windows 端只以 MSIX 分发：不产出任何 jpackage 安装器。
            // AppImage 是「应用目录」本身，也是 createReleaseDistributable 的产物格式，
            // 作为 createMsix 的输入存在，不作为对外分发形式。
            targetFormats(TargetFormat.AppImage)
            packageName = "NotifyRelay"
            packageVersion = "1.0.0"
            appResourcesRootDir.set(distributableAppResources)
            // jpackage 默认推断的模块集不含以下内容，缺失项只在打包运行时暴露：
            // java.net.http（余额轮询的 HttpClient）、jdk.unsupported（sun.misc.Unsafe）、
            // jdk.zipfs（jar/资源读取）、jdk.charsets（非 latin-1 字符集）、java.naming。
            modules("java.net.http", "jdk.unsupported", "jdk.zipfs", "jdk.charsets", "java.naming")
            windows {
                // 不显示控制台窗口：直接运行 exe 时无额外黑窗
                console = false
                // flatMap 保留任务依赖：Gradle 据此把 generateIconIco 排到打包之前，
                // 不依赖插件内部任务名（打包另有 ...Impl 实现任务，按名字匹配不可靠）
                iconFile.set(generateIconIco.flatMap { iconIcoFile })
            }
        }
    }
}
