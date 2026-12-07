package com.xzyht.notifyrelay.shared.ui.common.glass

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.shared.platform.port.system.LocalPreferencePort
import com.xzyht.notifyrelay.shared.platform.port.system.PreferencePort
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
 * 按配置生成材质。
 *
 * 档位决定基础预设，模糊半径由配置覆盖；alpha 由各组件自己的 alpha/surfaceAlpha 参数承担。
 * 参考 legado HazeLegado 的档位模式，底层仍为 miuix-material 的预设材质。
 *
 * appearance 为当前玻璃外观配置。
 * @param dialog 对话框与抽屉用 dialogGlass，其余浮动表面用 puredThinGlass。
 */
@Composable
fun GlassAppearance.material(dialog: Boolean = false): GlassMaterial {
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val radius = blurRadius.dp
    return when {
        dialog -> GlassMaterials.dialogGlass(isDark).copy(blurRadius = radius)
        tier == GlassTier.Regular || tier == GlassTier.Custom -> GlassMaterials.popupViewGlass(isDark).copy(blurRadius = radius)
        tier == GlassTier.UltraThinPlus -> GlassMaterials.puredThinGlass(isDark).copy(blurRadius = radius)
        else -> GlassMaterials.puredThinGlass(isDark).copy(blurRadius = radius)
    }
}

/**
 * 按配置生成光学样式。
 *
 * 液态玻璃档位以 miuix 的 bionic 样式为基底，强化折射率、反射与边缘厚度，
 * 使表面呈现透镜般的折射与受光边缘。其余档位沿用主题默认样式。
 *
 * @param isDark 是否深色主题。
 */
@Composable
fun GlassAppearance.style(isDark: Boolean): GlassStyle {
    if (tier != GlassTier.LiquidGlass) return GlassDefaults.style(isDark)
    val base = GlassStyles.BionicMediumDemiboldMotion
    return base.copy(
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

/** 档位对应的表面透明度倍率。 */
val GlassAppearance.surfaceAlphaMultiplier: Float
    get() =
        when (tier) {
            GlassTier.LiquidGlass, GlassTier.UltraThinPlus -> 0.85f
            GlassTier.UltraThin -> 1f
            GlassTier.Regular, GlassTier.Custom -> surfaceAlpha.coerceIn(0, 100) / 100f
        }
