package com.xzyht.notifyrelay.shared.ui.common.glass

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.shared.platform.port.system.LocalPreferencePort
import com.xzyht.notifyrelay.shared.platform.port.system.PreferencePort
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassEdge
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassReflect
import top.yukonga.miuix.kmp.material.GlassRefract
import top.yukonga.miuix.kmp.material.GlassStyle
import top.yukonga.miuix.kmp.material.GlassStyles
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 玻璃外观档位。
 *
 * 对应 legado HazeLegado 的四档：超薄透亮、超薄、常规与自定义。档位只改变材质浓度，
 * 不改变采样拓扑；组件仍按 AppGlass 的门面切换形态。
 */
enum class GlassTier(
    val storageValue: String,
) {
    LiquidGlass("liquid_glass"),
    UltraThinPlus("ultra_thin_plus"),
    UltraThin("ultra_thin"),
    Regular("regular"),
    Custom("custom"),
    ;

    companion object {
        fun fromStorage(value: String?): GlassTier = entries.firstOrNull { it.storageValue == value } ?: LiquidGlass

        /** 自定义档位的缺省强度。 */
        const val DEFAULT_BLUR_RADIUS_DP = 24

        /** 自定义档位的缺省表面不透明度（百分比）。 */
        const val DEFAULT_SURFACE_ALPHA = 73
    }
}

/** 玻璃外观配置：档位、模糊半径（dp）与表面不透明度（百分比）。 */
data class GlassAppearance(
    val tier: GlassTier,
    val blurRadius: Int,
    val surfaceAlpha: Int,
    val progressiveBlur: Boolean,
) {
    companion object {
        const val KEY_TIER = "glass_tier"
        const val KEY_BLUR_RADIUS = "glass_blur_radius"
        const val KEY_SURFACE_ALPHA = "glass_surface_alpha"
        const val KEY_PROGRESSIVE_BLUR = "glass_progressive_blur"

        val DEFAULT =
            GlassAppearance(
                tier = GlassTier.LiquidGlass,
                blurRadius = GlassTier.DEFAULT_BLUR_RADIUS_DP,
                surfaceAlpha = GlassTier.DEFAULT_SURFACE_ALPHA,
                progressiveBlur = false,
            )
    }
}

/** 读取并订阅玻璃外观配置；端口缺失时返回默认值。 */
@Composable
fun rememberGlassAppearance(): GlassAppearance = readAppearance(LocalPreferencePort.current)

private fun readAppearance(port: PreferencePort?): GlassAppearance =
    if (port == null) {
        GlassAppearance.DEFAULT
    } else {
        GlassAppearance(
            tier = GlassTier.fromStorage(port.getString(GlassAppearance.KEY_TIER, GlassTier.LiquidGlass.storageValue)),
            blurRadius = port.getInt(GlassAppearance.KEY_BLUR_RADIUS, GlassTier.DEFAULT_BLUR_RADIUS_DP),
            surfaceAlpha = port.getInt(GlassAppearance.KEY_SURFACE_ALPHA, GlassTier.DEFAULT_SURFACE_ALPHA),
            progressiveBlur = port.getBoolean(GlassAppearance.KEY_PROGRESSIVE_BLUR, false),
        )
    }

/**
 * 档位对应的材质。
 *
 * 材质带模糊半径与三层颜色层，档位据此改变表面浓度：越薄的档位叠得越淡、背景透出越多，
 * 常规档最浓。弹窗与抽屉在材质之上还要承托按钮与列表，因此在同一档位基础上再叠一层
 * 表面色，避免内容与背后的页面混读。
 *
 * @param dialog 对话框与抽屉；叠一层表面色提高可读性。
 */
@Composable
fun GlassAppearance.material(dialog: Boolean = false): GlassMaterial {
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val radius = blurRadius.dp
    val base =
        when (tier) {
            GlassTier.LiquidGlass -> GlassMaterials.popupViewGlass(isDark)
            GlassTier.UltraThinPlus -> GlassMaterials.puredThinGlass(isDark)
            GlassTier.UltraThin -> GlassMaterials.puredThinGlass(isDark)
            GlassTier.Regular -> GlassMaterials.popupViewGlass(isDark)
            GlassTier.Custom -> GlassMaterials.popupViewGlass(isDark)
        }
    val resolved =
        if (!dialog) {
            base
        } else {
            base.copy(third = GlassColorLayer(MiuixTheme.colorScheme.surfaceContainer, GlassColorBlendMode.SrcOver))
        }
    return resolved.copy(blurRadius = radius)
}

/**
 * 档位对应的光学样式。
 *
 * 四个档位各有自己的基底：液态玻璃用 bionic 晶体系列、超薄透亮用 low-contrast、超薄用 thin、
 * 常规用 regular、自定义按强度插值。档位之间在折射率、反射强度、边缘厚度与表面亮度上都不同，
 * 因此切换档位时表面的透镜感与受光边缘会一起变，而不只是模糊半径。
 *
 * @param isDark 是否深色主题。
 */
@Composable
fun GlassAppearance.style(isDark: Boolean): GlassStyle =
    when (tier) {
        GlassTier.LiquidGlass -> LANE_LIQUID
        GlassTier.UltraThinPlus ->
            GlassStyles.forTheme(
                isDark = isDark,
                light = GlassStyles.CommonMediumThinLow,
                dark = GlassStyles.CommonMediumThinLow,
            )
        GlassTier.UltraThin ->
            GlassStyles.forTheme(
                isDark = isDark,
                light = GlassStyles.CommonSmallThin,
                dark = GlassStyles.CommonSmallThin,
            )
        GlassTier.Regular -> GlassDefaults.style(isDark)
        GlassTier.Custom ->
            GlassStyles.forTheme(
                isDark = isDark,
                light = GlassStyles.CommonMediumRegularLowLight,
                dark = GlassStyles.CommonMediumRegularDark,
            )
    }

/** 液态玻璃：bionic 基底强化折射、反射与边缘，呈透镜感。 */
private val LANE_LIQUID: GlassStyle =
    GlassStyles.BionicMediumDemiboldMotion.let { base ->
        base.copy(
            refract = GlassRefract(ior = 1.5f),
            reflect = GlassReflect(lighten = base.reflect.lighten, strength = base.reflect.strength * 1.15f),
            edge =
                GlassEdge(
                    width = base.edge.width,
                    pow = base.edge.pow,
                    thickness = base.edge.thickness * 1.2f,
                    reflectOffset = base.edge.reflectOffset,
                ),
        )
    }

/**
 * 档位对应的表面透明度倍率。
 *
 * 越薄的档位让更多背景透出来；常规与自定义由用户配置的表面不透明度决定。
 */
val GlassAppearance.surfaceAlphaMultiplier: Float
    get() =
        when (tier) {
            GlassTier.LiquidGlass -> 0.75f
            GlassTier.UltraThinPlus -> 0.55f
            GlassTier.UltraThin -> 0.4f
            GlassTier.Regular -> 0.9f
            GlassTier.Custom -> surfaceAlpha.coerceIn(0, 100) / 100f
        }
