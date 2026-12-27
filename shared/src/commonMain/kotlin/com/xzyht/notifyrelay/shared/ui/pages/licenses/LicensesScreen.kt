package com.xzyht.notifyrelay.shared.ui.pages.licenses

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.xzyht.notifyrelay.shared.ui.common.entry.InfoEntry
import com.xzyht.notifyrelay.shared.ui.common.entry.InfoSection
import com.xzyht.notifyrelay.shared.ui.common.entry.InfoSectionsPage
import com.xzyht.notifyrelay.shared.ui.guide.LocalGuideResources

/**
 * 开源许可页：第三方库与许可协议分节列出，点击条目进入详情。
 *
 * 数据来自构建期扫描依赖生成的 aboutlibraries.json，由宿主经 [LocalGuideResources]
 * 的 raw 资源通道注入：Android 注入 APK 内那份，桌面端注入自己那份；未注入时按空清单渲染。
 *
 * @param onBack 返回动作
 */
@Composable
fun LicensesScreen(onBack: () -> Unit) {
    val readRawText = LocalGuideResources.current?.readRawText
    val sections =
        remember(readRawText) {
            listOf(projectLicenseSection()) +
                (readRawText?.invoke("aboutlibraries")?.let(::parseLicenseSections) ?: emptyList<InfoSection>())
        }

    InfoSectionsPage(
        title = "开源许可",
        onBack = onBack,
        sections = sections,
        emptyText = "未找到许可数据",
        clickable = true,
    )
}

private fun projectLicenseSection(): InfoSection =
    InfoSection(
        title = "项目与 MiPlay 组件",
        description = "许可证与源码",
        entries =
            listOf(
                InfoEntry(
                    id = "notifyrelay-license",
                    title = "NotifyRelay",
                    summary = "AGPL-3.0-only",
                    detail = "NotifyRelay 自有源码以 AGPL-3.0-only 发布；此前发布的版本继续使用 MIT License。",
                    url = "https://github.com/NotifyRelay/Android/blob/main/LICENSE",
                ),
                InfoEntry(
                    id = "miplay-core-license",
                    title = "MiPlayOut",
                    summary = "GPL-3.0-only",
                    detail = "MiPlay 投送协议内核，作为核心仓库的嵌套子模块引入，源码保留 GPL-3.0-only。",
                    url = "https://github.com/xzy-nine-common/MiPlayOut",
                ),
                InfoEntry(
                    id = "fusionplay-license",
                    title = "MiPlayOn（AirPlay / DLNA 接收）",
                    summary = "AGPL-3.0-only",
                    detail = "MiPlay、AirPlay 与 DLNA 音频接收库，作为核心仓库的嵌套子模块引入，源码保留 AGPL-3.0-only。",
                    url = "https://github.com/xzy-nine-common/MiPlayOn",
                ),
                InfoEntry(
                    id = "rusty-aac-license",
                    title = "rusty_aac",
                    summary = "Apache-2.0",
                    detail = "纯度 Rust AAC-LC 编码器，用于 MiPlay 发送侧音频编码。",
                    url = "https://crates.io/crates/rusty_aac",
                ),
            ),
    )
