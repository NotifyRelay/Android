package com.xzyht.notifyrelay.shared.ui.pages.licenses

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
            readRawText?.invoke("aboutlibraries")?.let(::parseLicenseSections) ?: emptyList<InfoSection>()
        }

    InfoSectionsPage(
        title = "开源许可",
        onBack = onBack,
        sections = sections,
        emptyText = "未找到许可数据",
        clickable = true,
    )
}
