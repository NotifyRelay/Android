package com.xzyht.notifyrelay.feature.notification.superisland.formatter

import com.xzyht.notifyrelay.superislandui.island.model.toOrgJsonString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 复刻载荷的应用图标字段补全。
 *
 * 来源设备的桌面图标随 `miui.focus.pics` 的 [PIC_APP_ICON] 传入。系统渲染下列字段时，
 * 字段缺失或空白即取**当前应用**的图标：本端复刻出的通知属于本应用，直接发送会让这些位置显示本应用图标，
 * 而不是来源应用的图标。故在透传前把缺失值指向 [PIC_APP_ICON]。
 *
 * 补全字段（依据《小米澎湃OS 岛通知开发指南》与《模板库》中「不传默认为应用图标」的口径）：
 * - `param_v2.aodPic` / `tickerPic` / `tickerPicDark`；
 * - `param_island.bigIslandArea.imageTextInfoLeft.picInfo.pic` 与 `param_island.smallIslandArea.picInfo.pic`，
 *   仅当 `picInfo.type` 为 1（应用图标）时。
 *
 * 只补 `pic` 缺失的情况：小岛不含 `picInfo` 时是纯文本组件，补图标会改变来源的排版，
 * 此时小岛按文档兜底取大岛 A 区图标，A 区已由本类补齐。
 */
object SuperIslandAppIconFallback {
    /** 源应用桌面图标在 `miui.focus.pics` 中的 key（发送端注入）。 */
    const val PIC_APP_ICON = "miui.focus.pic_app_icon"

    /** `picInfo.type` 的 appIcon 取值。 */
    private const val PIC_TYPE_APP_ICON = 1

    /** 缺失时系统回落应用图标的 `param_v2` 顶层图标字段。 */
    private val PARAM_V2_PIC_KEYS = listOf("aodPic", "tickerPic", "tickerPicDark")

    /**
     * 补全 [param] 中缺失的应用图标字段。
     *
     * @param param 已包成 `{"param_v2": ...}` 的复刻载荷
     * @param picMap 本条通知的图片映射；其中 [PIC_APP_ICON] 非空白时才补全
     * @return 补全后的载荷；无需补全、或载荷结构不满足补全前提时返回 [param] 原值
     */
    fun apply(
        param: String?,
        picMap: Map<String, String>?,
    ): String? {
        if (param.isNullOrBlank()) return param
        if (picMap?.get(PIC_APP_ICON).isNullOrBlank()) return param

        val root =
            try {
                Json.parseToJsonElement(param) as? JsonObject ?: return param
            } catch (_: Exception) {
                return param
            }
        val paramV2 = root["param_v2"] as? JsonObject ?: return param

        val patched = patchParamV2(paramV2)
        if (patched === paramV2) return param

        val newRoot = LinkedHashMap(root).apply { put("param_v2", patched) }
        return JsonObject(newRoot).toOrgJsonString()
    }

    /** 补全 `param_v2` 与其下的岛区域；无字段变化时返回入参本身。 */
    private fun patchParamV2(paramV2: JsonObject): JsonObject {
        val patched = LinkedHashMap(paramV2)

        PARAM_V2_PIC_KEYS.forEach { key ->
            if (patched[key].isAbsentOrBlank()) patched[key] = JsonPrimitive(PIC_APP_ICON)
        }

        val island = paramV2["param_island"] as? JsonObject
        if (island != null) {
            patchIsland(island)?.let { patched["param_island"] = it }
        }

        return if (patched == paramV2) paramV2 else JsonObject(patched)
    }

    /** 补全岛区域内的 appIcon 型 `picInfo`；无字段变化时返回 null。 */
    private fun patchIsland(island: JsonObject): JsonObject? {
        val patched = LinkedHashMap(island)
        var changed = false

        (island["smallIslandArea"] as? JsonObject)?.let { area ->
            fillAppIconPic(area)?.let {
                patched["smallIslandArea"] = it
                changed = true
            }
        }

        (island["bigIslandArea"] as? JsonObject)?.let { area ->
            (area["imageTextInfoLeft"] as? JsonObject)?.let { left ->
                fillAppIconPic(left)?.let {
                    val newArea = LinkedHashMap(area).apply { put("imageTextInfoLeft", it) }
                    patched["bigIslandArea"] = JsonObject(newArea)
                    changed = true
                }
            }
        }

        return if (changed) JsonObject(patched) else null
    }

    /**
     * 为 appIcon 型的 `picInfo` 补入 `pic`。
     *
     * @return 补入后的容器；`picInfo` 缺失、类型不是应用图标或 `pic` 已有值时返回 null
     */
    private fun fillAppIconPic(container: JsonObject): JsonObject? {
        val picInfo = container["picInfo"] as? JsonObject ?: return null
        if (picType(picInfo) != PIC_TYPE_APP_ICON) return null
        if (!picInfo["pic"].isAbsentOrBlank()) return null
        val newPicInfo = LinkedHashMap(picInfo).apply { put("pic", JsonPrimitive(PIC_APP_ICON)) }
        return JsonObject(LinkedHashMap(container).apply { put("picInfo", JsonObject(newPicInfo)) })
    }

    private fun picType(picInfo: JsonObject): Int? = (picInfo["type"] as? JsonPrimitive)?.content?.toIntOrNull()

    /** 缺失、JSON null 或空白字符串视为「未配置」。 */
    private fun JsonElement?.isAbsentOrBlank(): Boolean =
        when (this) {
            null, is JsonNull -> true
            is JsonPrimitive -> content.isBlank()
            else -> false
        }
}
