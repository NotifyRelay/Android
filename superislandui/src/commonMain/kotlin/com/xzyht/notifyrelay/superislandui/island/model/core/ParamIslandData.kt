package com.xzyht.notifyrelay.superislandui.island.model.core

import com.xzyht.notifyrelay.superislandui.island.model.component.ProgressInfo
import com.xzyht.notifyrelay.superislandui.island.model.component.parseProgressInfo
import com.xzyht.notifyrelay.superislandui.island.model.firstNonBlankString
import com.xzyht.notifyrelay.superislandui.island.model.optArrayOrNull
import com.xzyht.notifyrelay.superislandui.island.model.optBooleanOr
import com.xzyht.notifyrelay.superislandui.island.model.optIntOr
import com.xzyht.notifyrelay.superislandui.island.model.optObjectOrNull
import com.xzyht.notifyrelay.superislandui.island.model.optStringOr
import com.xzyht.notifyrelay.superislandui.island.parse.BigIslandArea
import com.xzyht.notifyrelay.superislandui.island.parse.parseBigIslandArea
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/**
 * 解析 param_island 节点，提取小�?大岛摘要所需的基础文本与图标信息�?
 */
data class ParamIsland(
    val smallIslandArea: SmallIslandArea? = null,
    val bigIslandArea: BigIslandArea? = null,
    /** 文字强调色（#AARRGGBB 或 #RRGGBB）：showHighlightColor 为 true 的文本使用。 */
    val highlightColor: String? = null,
    // 岛属性：决定岛是否允许自动收起与排序
    val islandProperty: Int? = null, // 1 信息展示为主，2 操作为主
    val islandTimeout: Int? = null, // 岛自动消失时间，单位秒
    val dismissIsland: Boolean? = null, // 摘要态消失
    val islandOrder: Boolean? = null, // 更新时是否更新排序
    val shareData: ShareData? = null, // 拖拽分享：卡片图片、标题、正文与分享内容
)

/**
 * 拖拽分享数据。
 *
 * @param pic 拖拽卡片上的展示图片键
 * @param title 拖拽卡片标题
 * @param content 拖拽卡片正文
 * @param shareContent 实际分享出去的内容
 */
data class ShareData(
    val pic: String? = null,
    val title: String? = null,
    val content: String? = null,
    val shareContent: String? = null,
)

data class SmallIslandArea(
    val primaryText: String? = null,
    val secondaryText: String? = null,
    val iconKey: String? = null,
    val progressInfo: ProgressInfo? = null,
    /** 小图标（combinePicInfo 的 type=5）：叠在主图标角上。 */
    val smallIconKey: String? = null,
)

fun parseParamIsland(
    json: JsonObject,
    picFunction: String? = null,
    aodPic: String? = null,
): ParamIsland {
    val small =
        json.optObjectOrNull("smallIslandArea")?.let { parseSmallIslandArea(it) }
            ?: json.optObjectOrNull("smallIsland")?.let { parseSmallIslandArea(it) }
    val bigJson = json.optObjectOrNull("bigIslandArea") ?: json.optObjectOrNull("bigIsland")
    val big = parseBigIslandArea(bigJson, picFunction, aodPic)
    val highlightColor = json.optStringOr("highlightColor", "").takeIf { it.isNotBlank() }
    return ParamIsland(
        smallIslandArea = small,
        bigIslandArea = big,
        highlightColor = highlightColor,
        islandProperty = json.optIntOr("islandProperty", -1).takeIf { it != -1 },
        islandTimeout = json.optIntOr("islandTimeout", -1).takeIf { it != -1 },
        dismissIsland = json.optBooleanOr("dismissIsland", false),
        islandOrder = json.optBooleanOr("islandOrder", false),
        shareData =
            json.optObjectOrNull("shareData")?.let { share ->
                ShareData(
                    pic = share.optStringOr("pic", "").takeIf { it.isNotBlank() },
                    title = share.optStringOr("title", "").takeIf { it.isNotBlank() },
                    content = share.optStringOr("content", "").takeIf { it.isNotBlank() },
                    shareContent = share.optStringOr("shareContent", "").takeIf { it.isNotBlank() },
                )
            },
    )
}

private fun parseSmallIslandArea(obj: JsonObject): SmallIslandArea {
    val primary = extractPrimaryText(obj)
    val secondary = extractSecondaryText(obj)
    val icon = extractIconKey(obj)
    val combine = obj.optObjectOrNull("combinePicInfo")
    val combineIcon =
        combine
            ?.optObjectOrNull("picInfo")
            ?.optStringOr("pic", "")
            ?.takeIf { it.isNotBlank() }
    val progressInfo =
        combine
            ?.optObjectOrNull("progressInfo")
            ?.let { parseProgressInfo(it) }
    // combinePicInfo 的 smallPicInfo（type=5）：角标小图标
    val smallIcon =
        combine
            ?.optObjectOrNull("smallPicInfo")
            ?.optStringOr("pic", "")
            ?.takeIf { it.isNotBlank() }
    val finalIcon = combineIcon ?: icon
    return SmallIslandArea(
        primaryText = primary,
        secondaryText = secondary,
        iconKey = finalIcon,
        progressInfo = progressInfo,
        smallIconKey = smallIcon,
    )
}

private fun extractPrimaryText(obj: JsonObject): String? {
    val direct = obj.firstNonBlankString(PRIMARY_TEXT_KEYS)
    if (direct != null) return direct
    for (nestedKey in NESTED_TEXT_KEYS) {
        obj.optObjectOrNull(nestedKey)?.let { nested ->
            val value = extractPrimaryText(nested)
            if (!value.isNullOrBlank()) return value
        }
    }
    val fromArray = firstFromArrays(obj) { extractPrimaryText(it) }
    return fromArray?.takeIf { it.isNotBlank() }
}

private fun extractSecondaryText(obj: JsonObject): String? {
    val direct = obj.firstNonBlankString(SECONDARY_TEXT_KEYS)
    if (direct != null) return direct
    for (nestedKey in NESTED_TEXT_KEYS) {
        obj.optObjectOrNull(nestedKey)?.let { nested ->
            val value = extractSecondaryText(nested)
            if (!value.isNullOrBlank()) return value
        }
    }
    val fromArray = firstFromArrays(obj) { extractSecondaryText(it) }
    return fromArray?.takeIf { it.isNotBlank() }
}

private fun extractIconKey(obj: JsonObject): String? {
    val direct = obj.firstNonBlankString(ICON_TEXT_KEYS)
    if (!direct.isNullOrBlank()) return direct
    for (nestedKey in ICON_OBJECT_KEYS) {
        obj.optObjectOrNull(nestedKey)?.let { nested ->
            val nestedValue = extractIconKey(nested)
            if (!nestedValue.isNullOrBlank()) return nestedValue
        }
    }
    val fromArray = firstFromArrays(obj) { extractIconKey(it) }
    return fromArray?.takeIf { it.isNotBlank() }
}

private fun <T> firstFromArrays(
    obj: JsonObject,
    extractor: (JsonObject) -> T?,
): T? {
    for (arrayKey in ARRAY_KEYS) {
        val arr = obj.optArrayOrNull(arrayKey) ?: continue
        val result = firstFromArray(arr, extractor)
        if (result != null) return result
    }
    return null
}

private fun <T> firstFromArray(
    array: JsonArray,
    extractor: (JsonObject) -> T?,
): T? {
    for (index in 0 until array.size) {
        val child = array.optObjectOrNull(index) ?: continue
        val value = extractor(child)
        if (value != null) return value
    }
    return null
}

private val PRIMARY_TEXT_KEYS =
    arrayOf(
        "title",
        "primaryText",
        "frontTitle",
        "mainText",
        "mainTitle",
        "largeText",
        "bigText",
        "text",
    )

private val SECONDARY_TEXT_KEYS =
    arrayOf(
        "content",
        "secondaryText",
        "subTitle",
        "subContent",
        "afterText",
        "tailText",
    )

private val ICON_TEXT_KEYS =
    arrayOf(
        "icon",
        "iconKey",
        "pic",
        "picContent",
        "picFunction",
        "picIcon",
        "picUrl",
        "src",
    )

private val ICON_OBJECT_KEYS =
    arrayOf(
        "iconInfo",
        "picInfo",
        "icon",
        "animIconInfo",
        "imageInfo",
        "imageIcon",
    )

private val NESTED_TEXT_KEYS =
    arrayOf(
        "textInfo",
        "leftTextInfo",
        "iconTextInfo",
        "imageTextInfoLeft",
        "imageTextInfoRight",
        "imageTextInfo",
        "smallTextInfo",
    )

private val ARRAY_KEYS =
    arrayOf(
        "components",
        "componentList",
        "items",
        "subItems",
    )
