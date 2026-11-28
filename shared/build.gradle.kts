plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    // JVM 目标：供桌面端复用 UI 层
    jvm()

    // AGP 9 的 KMP 库插件：Android 目标配置位于 kotlin 块内的 android 块。
    android {
        namespace = "notifyrelay.shared"
        compileSdk {
            version =
                release(
                    libs.versions.compileSdk
                        .get()
                        .toInt(),
                ) {
                    minorApiLevel =
                        libs.versions.compileSdkMinor
                            .get()
                            .toInt()
                }
        }

        minSdk = 29

        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
        }

        // 启用测试编译，使 KGP 默认创建的 commonTest 源集被挂到 Android 目标的 compilation 上
        withHostTest {
        }

        withDeviceTest {
        }
    }

    sourceSets {
        commonMain.dependencies {
            // Compose 运行时、UI 与 @Preview 注解统一由 bundle 声明。
            implementation(libs.bundles.compose.multiplatform.common)
            implementation(libs.compose.multiplatform.components.resources)
            // material3 与 material-icons-extended 使用 androidx 条目：其 Gradle 模块含 metadata 变体，
            // org.jetbrains.compose 侧对应版本线不覆盖 1.13.0-rc01。
            implementation(libs.androidx.material3)
            implementation(libs.androidx.compose.material.icons.extended)
            implementation(libs.miuix.nav)
            implementation(libs.miuix.ui.kmp)
            // preference 组件的 KMP 坐标（MiuixSpinnerPreference 使用）
            implementation(libs.miuix.preference.kmp)
            // 扩展图标（ScrollableTopAppBarPage / DeleteButton 等使用 MiuixIcons.Extended）
            implementation(libs.miuix.icons)
            implementation(libs.kotlinx.serialization.json)
            // ViewModel 在公共源集的承载
            implementation(libs.androidx.lifecycle.viewmodel)
            // Paging 公共端（PagingSource / Pager / PagingData）
            implementation(libs.androidx.paging.common)
            implementation(libs.androidx.paging.compose)
            // 基础设施层（日志/平台标识/时间/摘要/文本/颜色工具）
            api(project(":base"))
            // 领域模型与契约
            api(project(":domain"))
            // 数据层仓储（超级岛设置页的镜像过滤条目、历史分页源共用同一份实现）
            implementation(project(":data"))
            // viewModel() 在公共源集可用（KMP 构件）
            implementation(libs.androidx.lifecycle.viewmodel.compose.kmp)
            // UpdateDialog 依赖的 ReleaseInfo 数据模型（KMP 库）
            implementation(project(":checkupdata"))
            // 超级岛公共 UI（音乐控制页复用媒体浮窗 MediaIslandCompose）
            implementation(project(":superislandui"))
        }

        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
