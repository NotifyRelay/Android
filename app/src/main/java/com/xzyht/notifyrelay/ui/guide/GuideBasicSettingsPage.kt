package com.xzyht.notifyrelay.ui.guide

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.shared.ui.guide.GuidePageFooter
import com.xzyht.notifyrelay.shared.ui.guide.GuidePageHeader
import com.xzyht.notifyrelay.shared.ui.guide.GuideSectionLabel
import com.xzyht.notifyrelay.shared.ui.pages.clipboard.UILocalFilter
import com.xzyht.notifyrelay.shared.ui.pages.clipboard.UIRemoteFilter
import com.xzyht.notifyrelay.shared.ui.pages.settings.UIAppearance
import com.xzyht.notifyrelay.shared.ui.pages.superisland.UISuperIslandSettings
import com.xzyht.notifyrelay.ui.pages.scrcpy.SettingsScrcpyScreen
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 引导页设置项通用容器。
 * 与 SettingsScreen 的子页保持一致，但完全使用引导页内部的“上一步 / 下一步”进行控制。
 */
@Composable
internal fun GuideSettingsPage(
    stepLabel: String,
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onNext: () -> Unit,
    nextText: String = "下一步",
    content: @Composable BoxScope.() -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .statusBarsPadding(),
    ) {
        GuidePageHeader(
            stepLabel = stepLabel,
            title = title,
            subtitle = subtitle,
        )

        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
        ) {
            content()
        }

        GuidePageFooter(
            hint = null,
            nextText = nextText,
            nextEnabled = true,
            onBack = onBack,
            onNext = onNext,
        )
    }
}

/**
 * 引导页外壳的可滚动变体：页头 + 纵向滚动内容 + 页脚。
 *
 * 权限页与设置总览页的内容比一屏高，需要滚动；外壳（贴顶、页头、滚动区、页脚）
 * 与 [GuideSettingsPage] 相同，只有内容区从固定高度的 Box 换成可滚动列。
 *
 * @param stepLabel 步骤标识。
 * @param title 页标题。
 * @param subtitle 页副标题。
 * @param onBack 点「上一步」的动作。
 * @param onNext 点「下一步」的动作。
 * @param nextText 「下一步」按钮文案。
 * @param nextEnabled 「下一步」是否可点击。
 * @param hint 页脚提示；null 时不显示。
 * @param hintColor 页脚提示的颜色，默认次要文字色。
 * @param content 滚动区内容。
 */
@Composable
internal fun GuideScrollingPage(
    stepLabel: String,
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onNext: () -> Unit,
    nextText: String = "下一步",
    nextEnabled: Boolean = true,
    hint: String? = null,
    hintColor: Color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .statusBarsPadding(),
    ) {
        GuidePageHeader(
            stepLabel = stepLabel,
            title = title,
            subtitle = subtitle,
        )

        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
            content = content,
        )

        GuidePageFooter(
            hint = hint,
            nextText = nextText,
            nextEnabled = nextEnabled,
            onBack = onBack,
            onNext = onNext,
            hintColor = hintColor,
        )
    }
}

/**
 * 基础设置总览页：参考 SettingsScreen 的设置项列表，
 * 每一项都进入引导页内部的对应设置页。
 */
@Composable
internal fun GuideSettingsOverviewPage(
    onOpenAppearance: () -> Unit,
    onOpenRemoteFilter: () -> Unit,
    onOpenLocalFilter: () -> Unit,
    onOpenSuperIsland: () -> Unit,
    onOpenScrcpy: () -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    GuideScrollingPage(
        stepLabel = "5 / 6",
        title = "基础设置",
        subtitle = "按你的偏好调整以下设置，进入应用后仍可随时修改",
        onBack = onBack,
        onNext = onNext,
        hint = "可直接下一步跳过设置",
    ) {
        GuideSectionLabel(
            title = "设置项",
            description = "选择需要调整的设置，也可以直接下一步继续",
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        ArrowPreference(
            title = "远程过滤",
            summary = "远程通知过滤与黑白名单",
            onClick = onOpenRemoteFilter,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 32.dp))
        ArrowPreference(
            title = "本地过滤",
            summary = "本机通知过滤设置",
            onClick = onOpenLocalFilter,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 32.dp))
        ArrowPreference(
            title = "超级岛",
            summary = "超级岛读取、显示与镜像过滤",
            onClick = onOpenSuperIsland,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 32.dp))
        ArrowPreference(
            title = "屏幕镜像",
            summary = "Scrcpy 屏幕镜像设置",
            onClick = onOpenScrcpy,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 32.dp))
        ArrowPreference(
            title = "外观",
            summary = "外观模式设置",
            onClick = onOpenAppearance,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

@Composable
internal fun GuideAppearancePage(
    selectedThemeIndex: Int,
    onThemeSelected: (Int) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    GuideSettingsPage(
        stepLabel = "5 / 6",
        title = "外观",
        subtitle = "选择应用使用的明暗模式",
        onBack = onBack,
        onNext = onNext,
    ) {
        Card(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
        ) {
            UIAppearance(
                themeBaseIndex = selectedThemeIndex,
                onThemeSelected = onThemeSelected,
                scrollable = false,
            )
        }
    }
}

@Composable
internal fun GuideRemoteFilterPage(
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    GuideSettingsPage(
        stepLabel = "5 / 6",
        title = "远程过滤",
        subtitle = "远程通知过滤与黑白名单",
        onBack = onBack,
        onNext = onNext,
    ) {
        UIRemoteFilter(modifier = Modifier.fillMaxSize())
    }
}

@Composable
internal fun GuideLocalFilterPage(
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    GuideSettingsPage(
        stepLabel = "5 / 6",
        title = "本地过滤",
        subtitle = "本机通知过滤设置",
        onBack = onBack,
        onNext = onNext,
    ) {
        UILocalFilter(modifier = Modifier.fillMaxSize())
    }
}

@Composable
internal fun GuideSuperIslandPage(
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    GuideSettingsPage(
        stepLabel = "5 / 6",
        title = "超级岛",
        subtitle = "超级岛读取、显示与镜像过滤",
        onBack = onBack,
        onNext = onNext,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            UISuperIslandSettings()
        }
    }
}

@Composable
internal fun GuideScrcpyPage(
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    GuideSettingsPage(
        stepLabel = "5 / 6",
        title = "屏幕镜像",
        subtitle = "Scrcpy 屏幕镜像设置",
        onBack = onBack,
        onNext = onNext,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            SettingsScrcpyScreen()
        }
    }
}
