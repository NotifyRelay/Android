package com.xzyht.notifyrelay.shared.ui.pages.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.shared.platform.port.system.LocalGlassRenderPort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalPreferencePort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalThemePort
import com.xzyht.notifyrelay.shared.ui.common.glass.AppDropdownPreference
import com.xzyht.notifyrelay.shared.ui.common.glass.GlassAppearance
import com.xzyht.notifyrelay.shared.ui.common.glass.GlassTier
import com.xzyht.notifyrelay.shared.ui.common.layout.topAppBarScrollInset
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

private val THEME_BASE_OPTIONS =
    listOf(
        "跟随系统" to 0,
        "浅色模式" to 1,
        "深色模式" to 2,
    )

private val GLASS_TIER_OPTIONS =
    listOf(
        "液态玻璃" to GlassTier.LiquidGlass,
        "超薄透亮" to GlassTier.UltraThinPlus,
        "超薄" to GlassTier.UltraThin,
        "常规" to GlassTier.Regular,
        "自定义" to GlassTier.Custom,
    )

/**
 * 外观设置内容
 *
 * 默认自管理主题状态并持久化；传入 [themeBaseIndex] / [onThemeSelected] 时进入受控模式，
 * 由调用方（如引导页）持有状态并处理变更，便于即时换肤。
 * 默认自带垂直滚动；当嵌入到外层滚动容器（如引导页基础设置）时需传 [scrollable] = false，
 * 避免嵌套滚动导致无限高度约束崩溃。
 *
 * 玻璃渲染开关不经参数传入：它由 [LocalGlassRenderPort] 单一持有，默认关闭；开启后
 * 各公共组件经 AppGlass 统一切换到玻璃形态。
 */
@Composable
fun UIAppearance(
    themeBaseIndex: Int? = null,
    onThemeSelected: ((Int) -> Unit)? = null,
    scrollable: Boolean = true,
) {
    val themePort = LocalThemePort.current
    val glassPort = LocalGlassRenderPort.current
    val preferencePort = LocalPreferencePort.current
    var localThemeBaseIndex by remember {
        mutableIntStateOf(themeBaseIndex ?: themePort.currentIndex())
    }
    var glassEnabled by remember { mutableStateOf(glassPort.enabled()) }
    var glassTier by remember {
        mutableStateOf(GlassTier.fromStorage(preferencePort?.getString(GlassAppearance.KEY_TIER, GlassTier.UltraThin.storageValue)))
    }
    var glassRadius by remember {
        mutableFloatStateOf((preferencePort?.getInt(GlassAppearance.KEY_BLUR_RADIUS, GlassTier.DEFAULT_BLUR_RADIUS_DP) ?: GlassTier.DEFAULT_BLUR_RADIUS_DP).toFloat())
    }
    var glassAlpha by remember {
        mutableFloatStateOf((preferencePort?.getInt(GlassAppearance.KEY_SURFACE_ALPHA, GlassTier.DEFAULT_SURFACE_ALPHA) ?: GlassTier.DEFAULT_SURFACE_ALPHA).toFloat())
    }
    var glassProgressive by remember {
        mutableStateOf(preferencePort?.getBoolean(GlassAppearance.KEY_PROGRESSIVE_BLUR, false) ?: false)
    }
    // 外部受控时以外部传入值为准
    val selectedIndex = themeBaseIndex ?: localThemeBaseIndex

    val topInset = topAppBarScrollInset()
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .then(
                    if (scrollable) {
                        Modifier.verticalScroll(rememberScrollState())
                    } else {
                        Modifier
                    },
                ).padding(top = topInset + 12.dp),
    ) {
        AppDropdownPreference(
            title = "外观模式",
            summary = THEME_BASE_OPTIONS.find { it.second == selectedIndex }?.first ?: "跟随系统",
            items = THEME_BASE_OPTIONS.map { it.first },
            selectedIndex = selectedIndex.coerceIn(0, THEME_BASE_OPTIONS.lastIndex),
            onSelectedIndexChange = { newIndex ->
                if (onThemeSelected != null) {
                    onThemeSelected(newIndex)
                } else {
                    localThemeBaseIndex = newIndex
                    themePort.setIndex(newIndex)
                }
            },
        )
        SwitchPreference(
            title = "玻璃渲染",
            summary = "统一切换卡片的玻璃形态，默认关闭",
            checked = glassEnabled,
            onCheckedChange = { enabled ->
                glassEnabled = enabled
                glassPort.setEnabled(enabled)
            },
        )
        AppDropdownPreference(
            title = "玻璃材质",
            summary = GLASS_TIER_OPTIONS.find { it.second == glassTier }?.first ?: "液态玻璃",
            items = GLASS_TIER_OPTIONS.map { it.first },
            selectedIndex = GLASS_TIER_OPTIONS.indexOfFirst { it.second == glassTier }.coerceAtLeast(0),
            onSelectedIndexChange = { index ->
                glassTier = GLASS_TIER_OPTIONS[index].second
                preferencePort?.putString(GlassAppearance.KEY_TIER, glassTier.storageValue)
            },
        )
        SliderPreference(
            title = "模糊半径",
            summary = glassRadius.toInt().toString() + " dp",
            value = glassRadius,
            valueRange = 8f..60f,
            onValueChange = { value ->
                glassRadius = value
                preferencePort?.putInt(GlassAppearance.KEY_BLUR_RADIUS, value.toInt())
            },
        )
        SliderPreference(
            title = "表面不透明度",
            summary = glassAlpha.toInt().toString() + "%",
            value = glassAlpha,
            valueRange = 0f..100f,
            onValueChange = { value ->
                glassAlpha = value
                preferencePort?.putInt(GlassAppearance.KEY_SURFACE_ALPHA, value.toInt())
            },
        )
        SwitchPreference(
            title = "渐进模糊",
            summary = "玻璃表面沿边缘渐隐",
            checked = glassProgressive,
            onCheckedChange = { enabled ->
                glassProgressive = enabled
                preferencePort?.putBoolean(GlassAppearance.KEY_PROGRESSIVE_BLUR, enabled)
            },
        )
    }
}
