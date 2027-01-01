plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    // JVM 目标：供桌面端复用领域模型与端口契约
    jvm()

    android {
        namespace = "com.xzyht.notifyrelay.domain"
        minSdk =
            libs.versions.minSdk
                .get()
                .toInt()

        withHostTest {
        }

        withDeviceTest {
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.androidx.collection)
            // 领域模型与契约仅依赖基础设施层
            api(project(":base"))

            // PairingViewModel 需要 ViewModel 与协程
            implementation(libs.androidx.lifecycle.viewmodel)

            // Paging 公共端（历史列表分页源返回类型）
            implementation(libs.androidx.paging.common)

            // ScrcpySettings 等配置模型带 @SerialName 持久化键名，与存储实现分离但需要序列化注解
            api(libs.kotlinx.serialization.json)

            // ImageBitmap（应用图标类型）
            implementation(libs.compose.multiplatform.ui)
        }

        commonTest.dependencies {
            implementation(kotlin("test"))
        }

        getByName("androidHostTest").dependencies {
            implementation(libs.junit)
        }
    }
}
