
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    // 开源许可：构建期扫描依赖，生成 res/raw/aboutlibraries.json
    alias(libs.plugins.aboutlibraries.android)
    id("kotlin-parcelize")
}

// 版本号由 version.properties 提供（update.yml 在 push 到 main 时按 commit 语义回写），
// 注入优先级：-PversionName/-PversionCode（gradle property）→ VERSION_NAME/VERSION_CODE（环境变量）
// → version.properties 固定值（本地构建使用）。
fun loadFixedVersion(): Pair<String, Int> {
    val props = Properties()
    val file = rootProject.file("version.properties")
    require(file.exists()) {
        "Missing version.properties. Provide -PversionName/-PversionCode (or env VERSION_NAME/VERSION_CODE) when building in CI."
    }
    file.inputStream().use { props.load(it) }

    val name =
        props.getProperty("versionName")
            ?: error("versionName is missing in version.properties")
    val code =
        props.getProperty("versionCode")?.toIntOrNull()
            ?: error("versionCode is missing or not an Int in version.properties")
    return name to code
}

val (fixedVersionName, fixedVersionCode) = loadFixedVersion()
val injectedVersionName =
    providers.gradleProperty("versionName").orNull
        ?: System.getenv("VERSION_NAME")
        ?: fixedVersionName
val injectedVersionCode =
    (
        providers.gradleProperty("versionCode").orNull
            ?: System.getenv("VERSION_CODE")
            ?: fixedVersionCode.toString()
    ).toIntOrNull() ?: fixedVersionCode

// AGP 9 的 KMP 库插件下，:shared 的 composeResources 不会自动进入安卓 assets，
// 这里同步一份到应用 assets（路径与 compose 资源访问器的包名一致）。
val sharedComposeAssetsDir = layout.buildDirectory.dir("generated/sharedComposeAssets")

val syncSharedComposeResources =
    tasks.register<Sync>("syncSharedComposeResources") {
        description = "把 :shared 的 composeResources 同步到应用 assets"
        group = "build"
        from(rootProject.layout.projectDirectory.dir("shared/src/commonMain/composeResources")) {
            into("composeResources/com.xzyht.notifyrelay.shared.generated.resources")
        }
        into(sharedComposeAssetsDir)
    }

tasks
    .matching { it.name.startsWith("mergeDebugAssets") || it.name.startsWith("mergeReleaseAssets") }
    .configureEach { dependsOn(syncSharedComposeResources) }

android {
    namespace = "com.xzyht.notifyrelay"
    defaultConfig {
        applicationId = "com.xzyht.notifyrelay"
        // 与 :shared 一致：下限来自 miuix-glass 传递依赖的 miuix-blur。
        minSdk = 33
        targetSdk =
            libs.versions.targetSdk
                .get()
                .toInt()
        // 使用 version.properties 提供的版本号（CI 语义化回写）
        versionCode = injectedVersionCode
        versionName = injectedVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        val keystorePath = System.getenv("KEYSTORE_PATH") ?: project.findProperty("KEYSTORE_PATH") as? String
        val signingStorePassword = System.getenv("STORE_PASSWORD") ?: project.findProperty("STORE_PASSWORD") as? String
        val signingKeyPassword = System.getenv("KEY_PASSWORD") ?: project.findProperty("KEY_PASSWORD") as? String
        val signingKeyAlias = System.getenv("KEY_ALIAS") ?: project.findProperty("KEY_ALIAS") as? String

        val localProps =
            Properties().apply {
                rootProject
                    .file("local.properties")
                    .takeIf { it.isFile }
                    ?.inputStream()
                    ?.use { load(it) }
            }
        val keyBaseDir = file(localProps.getProperty("KEYSTORE_PATH") ?: "PublicHub")
        val localPropFiles =
            listOf(
                rootProject.file("signing.local.properties"),
                File(keyBaseDir, "signing.local.properties"),
            )
        localPropFiles.filter { it.isFile }.forEach { file ->
            file.inputStream().use { localProps.load(it) }
        }
        val localKeystore =
            if (keyBaseDir.isFile) {
                keyBaseDir
            } else if (keyBaseDir.isDirectory) {
                keyBaseDir.listFiles()?.firstOrNull { it.isFile && it.name == "PublicHub.jks" }
                    ?: keyBaseDir.listFiles()?.firstOrNull { it.isFile && it.name == "PublicHub" }
            } else {
                null
            }

        val resolvedKeystore =
            keystorePath
                ?: localKeystore?.absolutePath
        val resolvedStorePassword = signingStorePassword ?: localProps.getProperty("STORE_PASSWORD")
        val resolvedKeyPassword = signingKeyPassword ?: localProps.getProperty("KEY_PASSWORD")
        val resolvedKeyAlias = signingKeyAlias ?: localProps.getProperty("KEY_ALIAS")
        val hasSigningCredentials = !resolvedKeystore.isNullOrBlank() && !resolvedStorePassword.isNullOrBlank() && !resolvedKeyPassword.isNullOrBlank() && !resolvedKeyAlias.isNullOrBlank()

        create("release") {
            if (hasSigningCredentials) {
                storeFile = rootProject.file(resolvedKeystore)
                storePassword = resolvedStorePassword
                keyAlias = resolvedKeyAlias
                keyPassword = resolvedKeyPassword
            }
        }
    }

    val releaseSigning = signingConfigs.getByName("release")

    buildTypes {
        getByName("debug") {
            signingConfig = releaseSigning
        }
        getByName("release") {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = releaseSigning
        }
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_26
        targetCompatibility = JavaVersion.VERSION_26
    }
    buildFeatures {
        compose = true
        buildConfig = true
        aidl = true
    }

    // 只在 release 构建时启用 ABI splits，debug 只生成 universal APK
    splits {
        abi {
            // 只在包含 Release 任务时启用分包，否则只 universal
            isEnable =
                project.gradle.startParameter.taskNames
                    .any { it.contains("Release") }
            reset()
            include("arm64-v8a", "x86_64")
            isUniversalApk = true
        }
    }

    sourceSets["main"].assets.srcDir(sharedComposeAssetsDir.get().asFile)

    // 配置资源打包选项，解决 META-INF/DEPENDENCIES 冲突问题
    packaging {
        resources {
            excludes += "META-INF/DEPENDENCIES"
        }
        jniLibs {
            // 16KB 页面大小支持：使用未压缩的共享库
            useLegacyPackaging = false
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_26)
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)

    // Compose 运行时与 UI 采用 Compose Multiplatform 坐标（版本由 CMP 统一决定）
    implementation(libs.bundles.compose.multiplatform.common)
    debugImplementation(libs.compose.multiplatform.ui.tooling)

    implementation(libs.compose.multiplatform.material3)

    // Android-only Compose 依赖
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.runtime.livedata)
    implementation(libs.androidx.remote.creation.compose)
    // Compose Pager 用于实现滑动切换（直接指定有效版本）
    implementation(libs.accompanist.pager.indicators)

    // AndroidX Lifecycle（提供 ViewTreeLifecycleOwner 等）
    implementation(libs.bundles.lifecycle)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // Room Database
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.room.paging)
    annotationProcessor(libs.androidx.room.compiler)

    // Paging 3
    implementation(libs.bundles.paging)

    // Miuix风格ui库
    implementation(libs.miuix.ui)
    // miuix-nav：KMP 导航运行时（返回栈、路由 DSL、predictive back）
    implementation(libs.miuix.nav)
    // kotlinx-serialization-json：Route 的 @Serializable 序列化
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.miuix.preference)
    implementation(libs.miuix.icons.symbol)

    // DataStore 持久化（设备名、规则设置）
    implementation(libs.bundles.datastore)
    // Gson 用于通知历史 JSON 文件读写
    implementation(libs.gson)
    // OkHttp & Okio 用于 WebSocket 和 IO
    implementation(libs.okhttp)
    implementation(libs.okio)
    // 局域网设备发现 jmdns
    implementation(libs.jmdns)

    // Coil: image loading (Kotlin + Coroutines friendly)
    implementation(libs.bundles.coil)

    // 依赖数据模块
    implementation(project(":data"))
    // 依赖领域模块（领域模型与端口契约）。:shared 已用 api 传递，此处显式声明是因为
    // :app 直接 import 142 处 notifyrelay.domain 类型，依赖关系不应靠传递可见性成立。
    implementation(project(":domain"))
    // 依赖 core 模块（Rust 核心，UniFFI 绑定）
    implementation(project(":core"))
    // 依赖base模块
    implementation(project(":base"))
    // 依赖checkupdata模块
    implementation(project(":checkupdata"))
    // 依赖superislandui模块
    implementation(project(":superislandui"))
    // 依赖scrcpy模块
    implementation(project(":scrcpy"))
    // KMP 公共端（平台标识、文本/摘要工具、存储 key、过滤默认常量）
    implementation(project(":shared"))
}

// 开源许可数据：构建期扫描依赖，由 AboutLibraries 插件生成 res/raw/aboutlibraries.json，
// 运行时只解析随 APK 分发的这份 JSON，不联网。
// 关闭远程抓取：许可证只保留 spdxId 与链接，条目点击时用浏览器打开，构建不依赖 spdx.org。
aboutLibraries {
    // 离线模式：不访问 spdx.org 与 GitHub API 拉取许可全文，产物只带标识与链接
    offlineMode.set(true)
    collect {
        fetchRemoteLicense.set(false)
        fetchRemoteFunding.set(false)
        includePlatform.set(false)
    }
    export {
        // 去掉对使用者无信息量的字段，减小产物体积
        excludeFields.set(setOf("generated", "developers", "organization", "scm", "funding", "content"))
    }
}

tasks.register("printVersionName") {
    description = "输出当前构建使用的版本名"
    doLast {
        println(injectedVersionName)
    }
}

// 编译期汇总权限说明，生成 res/raw/permission_notes.json（协议页 GuideAgreementPage 读取）。
//
// 权限说明有两个来源，合并在同一份产物里，Kotlin 侧不再手抄清单：
// 1) AndroidManifest.xml 中每个 <uses-permission> 紧邻上方的注释（含同行注释），用途来自注释；
// 2) app/permissions.json 声明的非 <uses-permission> 条目（通知访问、自启动、敏感通知等），
//    这类权限由系统设置或 appops 授予，不在 Manifest 里声明。
//
// 采用 res/raw 资源而非 BuildConfig，以避免 Java 11 不支持文本块导致的编译失败。
val generatePermissionNotes =
    tasks.register("generatePermissionNotes") {
        description = "从 AndroidManifest 注释与 permissions.json 生成 res/raw/permission_notes.json"
        val manifestFile = file("src/main/AndroidManifest.xml")
        val extraNotesFile = file("permissions.json")
        val outputFile = file("src/main/res/raw/permission_notes.json")
        inputs.files(manifestFile, extraNotesFile)
        outputs.file(outputFile)
        doLast {
            // 1) Manifest 注释：同行注释 <!-- 用途 --> <uses-permission .../> 与
            //    上一非空注释行 + 下一行 <uses-permission> 两种写法都接受。
            val text = manifestFile.readText()
            // 权限名 → 展示名与用途；Manifest 条目的展示名与权限名相同
            val notes = mutableListOf<Pair<String, Pair<String, String>>>()
            val inlineRegex =
                """<!--\s*(.*?)\s*-->\s*<uses-permission\s+android:name="([^"]+)""""
                    .toRegex()
            for (m in inlineRegex.findAll(text)) {
                val name = m.groupValues[2]
                notes.add(name to (name to m.groupValues[1]))
            }
            val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }
            var pendingComment: String? = null
            for (line in lines) {
                val comment = """<!--\s*(.*?)\s*-->""".toRegex().find(line)?.groupValues?.get(1)
                if (comment != null && inlineRegex.containsMatchIn(line)) continue
                if (comment != null) {
                    pendingComment = comment
                    continue
                }
                val perm =
                    """<uses-permission\s+android:name="([^"]+)""""
                        .toRegex()
                        .find(line)
                        ?.groupValues
                        ?.get(1)
                if (perm != null) {
                    if (pendingComment != null) notes.add(perm to (perm to pendingComment))
                    pendingComment = null
                } else {
                    pendingComment = null
                }
            }

            // 2) 非 <uses-permission> 条目：每行一个对象，id 为权限名或系统设置标识，
            //    title 为展示名，purpose 为展示给用户的用途说明。
            val extraText = extraNotesFile.readText()
            val entryRegex = """\{[^{}]*\}""".toRegex()
            val stringField = """"(\w+)"\s*:\s*"((?:[^"\\]|\\.)*)"""".toRegex()
            for (entryMatch in entryRegex.findAll(extraText)) {
                val fields =
                    stringField
                        .findAll(entryMatch.value)
                        .associate { it.groupValues[1] to it.groupValues[2].jsonUnescape() }
                val id = fields["id"] ?: continue
                val title = fields["title"] ?: id
                val purpose = fields["purpose"].orEmpty()
                notes.add(id to (title to purpose))
            }

            // 按 id 去重：Manifest 已声明的权限以注释为准，其余条目保持清单文件顺序
            val seen = mutableSetOf<String>()
            val ordered = notes.filter { seen.add(it.first) }
            val json =
                buildString {
                    append("[")
                    ordered.forEachIndexed { index, (id, value) ->
                        if (index > 0) append(",")
                        append("\n  {\"id\":\"").append(id.jsonEscape())
                        append("\",\"title\":\"").append(value.first.jsonEscape())
                        append("\",\"purpose\":\"").append(value.second.jsonEscape()).append("\"}")
                    }
                    append("\n]")
                }
            outputFile.parentFile.mkdirs()
            outputFile.writeText(json)
        }
    }

/** JSON 字符串转义：仅处理会破坏 JSON 结构的字符。 */
fun String.jsonEscape(): String =
    buildString {
        this@jsonEscape.forEach { c ->
            when (c) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(c)
            }
        }
    }

/** [jsonEscape] 的逆操作：按字符扫描还原清单文件里可能出现的转义。 */
fun String.jsonUnescape(): String =
    buildString {
        var i = 0
        while (i < this@jsonUnescape.length) {
            val c = this@jsonUnescape[i]
            if (c == '\\' && i + 1 < this@jsonUnescape.length) {
                when (val next = this@jsonUnescape[i + 1]) {
                    '"' -> append('"')
                    '\\' -> append('\\')
                    'n' -> append('\n')
                    'r' -> append('\r')
                    't' -> append('\t')
                    else -> {
                        append(c)
                        append(next)
                    }
                }
                i += 2
            } else {
                append(c)
                i++
            }
        }
    }

tasks.named("preBuild") {
    dependsOn(generatePermissionNotes)
}
