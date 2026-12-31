plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.ktlint)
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
        namespace = "com.xzyht.notifyrelay.shared"
        // 下限由 miuix-glass 的传递依赖 miuix-blur 决定，见下方依赖声明处。
        minSdk = 33

        // 启用测试编译，使 KGP 默认创建的 commonTest 源集被挂到 Android 目标的 compilation 上
        withHostTest {
            // 许可解析依赖的 aboutlibraries-core 在 Android 变体记录解析失败日志；
            // 纯 JVM 宿主测试没有 android.util.Log 实现，默认值返回避免吞掉解析结果。
            isReturnDefaultValues = true
        }

        withDeviceTest {
        }
    }

    sourceSets {
        commonMain.dependencies {
            // Compose 运行时、UI 与 @Preview 注解统一由 bundle 声明。
            implementation(libs.bundles.compose.multiplatform.common)
            implementation(libs.compose.multiplatform.components.resources)
            implementation(libs.compose.multiplatform.material3)
            // 窗口宽度分级由 Material3 的 WindowSizeClass 提供
            implementation(libs.compose.m3.window.size)
            implementation(libs.miuix.nav)
            implementation(libs.miuix.ui.kmp)
            // preference 组件的 KMP 坐标（MiuixSpinnerPreference 使用）
            implementation(libs.miuix.preference.kmp)
            // 可变字重符号图标库（MiuixIcons.Symbol.*）
            implementation(libs.miuix.icons.symbol)
            // 玻璃材质组件（悬浮底栏的玻璃形态）。传递引入 miuix-blur，其 AAR 要求 minSdk 33，
            // :shared 与 :app 的 minSdk 因此取 33。
            implementation(libs.miuix.glass.kmp)
            // 玻璃材质与着色器（GlassStyle / GlassShape / EdgeStroke 等）。
            implementation(libs.miuix.material)
            implementation(libs.kotlinx.serialization.json)
            // 虚拟按钮排序页的拖拽排序容器（KMP 多平台发布，jvm/android 均有变体）
            implementation(libs.reorderable)
            // ViewModel 在公共源集的承载
            implementation(libs.androidx.lifecycle.viewmodel)
            // Paging 公共端（PagingSource / Pager / PagingData）
            implementation(libs.androidx.paging.common)
            implementation(libs.androidx.paging.compose)
            // 基础设施层（日志/平台标识/时间/摘要/文本/颜色工具）
            api(project(":base"))
            // 领域模型与契约
            api(project(":domain"))
            // 数据层仓储与存储实现。用 implementation：:shared 只在方法体内部使用 :data 类型
            // （StoredFileTransferHistoryPort 的 Entity 转换、SuperIslandSettings 的仓储调用），
            // 公开签名里不再出现 :data 类型，消费方无需解析它们。
            implementation(project(":data"))
            // viewModel() 在公共源集可用（KMP 构件）
            implementation(libs.androidx.lifecycle.viewmodel.compose.kmp)
            // UpdateDialog 依赖的 ReleaseInfo 数据模型（KMP 库）
            implementation(project(":checkupdata"))
            // 开源许可数据解析（Libs.Builder 读取构建期生成的 aboutlibraries.json）
            implementation(libs.aboutlibraries.core)
            // 超级岛公共 UI（音乐控制页复用媒体浮窗 MediaIslandCompose）。MediaIslandCompose 是
            // Compose 函数，不进入 :shared 的公开签名，故保持 implementation。
            implementation(project(":superislandui"))
        }

        commonTest.dependencies {
            implementation(kotlin("test"))
        }

        getByName("androidHostTest").dependencies {
            // aboutlibraries-core 的 Android 变体通过 org.json 解析许可 JSON；
            // host test 的 android.jar 中 org.json 是返回默认值的桩，使用真实实现运行解析。
            implementation(libs.org.json)
        }
    }
}

compose.resources {
    publicResClass = true
    packageOfResClass = "com.xzyht.notifyrelay.shared.generated.resources"
}
