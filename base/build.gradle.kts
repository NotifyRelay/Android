plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.android.kotlin.multiplatform.library)
}

kotlin {
    // JVM 目标：供桌面端复用公共端实现
    jvm()

    android {
        namespace = "com.xzyht.notifyrelay.base"
        minSdk =
            libs.versions.minSdk
                .get()
                .toInt()

        optimization {
            consumerKeepRules.file("consumer-rules.pro")
        }

        // 启用测试编译，使 KGP 默认创建的 commonTest 源集被挂到 Android 目标的 compilation 上
        withHostTest {
        }

        withDeviceTest {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }

    sourceSets {
        // JVM 与 Android 共享的中间源集：两侧的 JDK 实现完全相同（如 MessageDigest 摘要），
        // 放在这里只需一份 actual，不必在各平台源集各写一遍。
        // 默认模板不含 jvm+android 合成组，故重新应用模板后再手动加这一层。
        applyDefaultHierarchyTemplate()
        val jvmAndAndroidMain by creating {
            dependsOn(commonMain.get())
        }
        jvmMain.get().dependsOn(jvmAndAndroidMain)
        androidMain.get().dependsOn(jvmAndAndroidMain)

        commonMain.dependencies {

            // ImageDecoding 与 SuperIslandImageUtils 的公开签名含 ImageBitmap、Color、AnnotatedString（CMP 公共端坐标），故须 api 传递
            api(libs.compose.multiplatform.ui)
            // appJson 是 public 的 Json 实例，消费方直接使用该类型，故须 api 传递
            api(libs.kotlinx.serialization.json)
            // 摘要与十六进制编码使用 Okio（KMP 坐标）
            implementation(libs.okio)
            // 时间戳格式化与时区偏移使用 kotlinx-datetime（KMP 公共端）
            implementation(libs.kotlinx.datetime)
            // HTML 实体解码与 font 标签解析使用 Ksoup（KMP 公共端）
            implementation(libs.ksoup)
            // 版本号比较使用 SemVer 库
            implementation(libs.semver)
            // 日志分发与滚动文件通道由 Kermit 提供
            implementation(libs.kermit)
            implementation(libs.kermit.io)
        }

        androidMain.dependencies {
            implementation(libs.androidx.core.ktx)
            implementation(libs.androidx.appcompat)
            implementation(libs.androidx.lifecycle.process)

            // ImageDecoding.android.kt 直接使用 androidMain 的 androidx.compose.ui 类型
            implementation(libs.androidx.compose.ui)
            // ImageUtils.loadBitmap 基于 Coil（同时传递 kotlinx-coroutines）
            implementation(libs.bundles.coil)
            // SecureKeyStorage 经 Tink 的 AndroidKeysetManager 与 Aead 访问 AndroidKeyStore
            implementation(libs.tink.android)
        }

        commonTest.dependencies {
            implementation(kotlin("test"))
        }

        getByName("androidHostTest").dependencies {
            implementation(libs.junit)
        }

        getByName("androidDeviceTest").dependencies {
            implementation(libs.androidx.junit)
            implementation(libs.androidx.espresso.core)
        }
    }
}
