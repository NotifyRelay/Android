package com.xzyht.notifyrelay.superislandui.island.model.core

import com.xzyht.notifyrelay.superislandui.island.model.ParamIslandDto
import com.xzyht.notifyrelay.superislandui.island.model.ShareDataDto
import com.xzyht.notifyrelay.superislandui.island.model.SmallIslandCombineDto
import com.xzyht.notifyrelay.superislandui.island.model.asJsonObjectOrNull
import com.xzyht.notifyrelay.superislandui.island.model.component.ProgressInfo
import com.xzyht.notifyrelay.superislandui.island.model.component.parseProgressInfo
import com.xzyht.notifyrelay.superislandui.island.model.decodeObjectOrNull
import com.xzyht.notifyrelay.superislandui.island.parse.BigIslandArea
import com.xzyht.notifyrelay.superislandui.island.parse.parseBigIslandArea
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/**
 * 解析 param_island 节点，提取小岛/大岛摘要所需的基础文本与图标信息。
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
    val dto = json.decodeObjectOrNull<ParamIslandDto>() ?: ParamIslandDto()
    val small =
        dto.smallIslandArea?.asJsonObjectOrNull()?.let { parseSmallIslandArea(it) }
            ?: dto.smallIsland?.asJsonObjectOrNull()?.let { parseSmallIslandArea(it) }
    val bigJson = dto.bigIslandArea?.asJsonObjectOrNull() ?: dto.bigIsland?.asJsonObjectOrNull()
    val big = parseBigIslandArea(bigJson, picFunction, aodPic)
    val highlightColor = dto.highlightColor.takeIf { it.isNotBlank() }
    val shareDto = dto.shareData?.asJsonObjectOrNull()?.decodeObjectOrNull<ShareDataDto>()
    return ParamIsland(
        smallIslandArea = small,
        bigIslandArea = big,
        highlightColor = highlightColor,
        islandProperty = dto.islandProperty?.takeIf { it != -1 },
        islandTimeout = dto.islandTimeout?.takeIf { it != -1 },
        dismissIsland = dto.dismissIsland ?: false,
        islandOrder = dto.islandOrder ?: false,
        shareData =
            shareDto?.let { share ->
                ShareData(
                    pic = share.pic.takeIf { it.isNotBlank() },
                    title = share.title.takeIf { it.isNotBlank() },
                    content = share.content.takeIf { it.isNotBlank() },
                    shareContent = share.shareContent.takeIf { it.isNotBlank() },
                )
            },
    )
}

private fun parseSmallIslandArea(obj: JsonObject): SmallIslandArea {
    val primary = extractPrimaryText(obj)
    val secondary = extractSecondaryText(obj)
    val icon = extractIconKey(obj)
    val combine = obj["combinePicInfo"]?.asJsonObjectOrNull()
    val combineDto = combine?.decodeObjectOrNull<SmallIslandCombineDto>() ?: SmallIslandCombineDto()
    val combineIcon =
        combineDto.picInfo
            ?.asJsonObjectOrNull()
            ?.decodeObjectOrNull<com.xzyht.notifyrelay.superislandui.island.model.PicInfoLiteDto>()
            ?.pic
            ?.takeIf { it.isNotBlank() }
    val progressInfo =
        combineDto.progressInfo
            ?.asJsonObjectOrNull()
            ?.let { parseProgressInfo(it) }
    // combinePicInfo 的 smallPicInfo（type=5）：角标小图标
    val smallIcon =
        combineDto.smallPicInfo
            ?.asJsonObjectOrNull()
            ?.decodeObjectOrNull<com.xzyht.notifyrelay.superislandui.island.model.PicInfoLiteDto>()
            ?.pic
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
    val direct = obj.firstNonBlank(PRIMARY_TEXT_KEYS)
    if (direct != null) return direct
    for (nestedKey in NESTED_TEXT_KEYS) {
        obj[nestedKey]?.asJsonObjectOrNull()?.let { nested ->
            val value = extractPrimaryText(nested)
            if (!value.isNullOrBlank()) return value
        }
    }
    val fromArray = firstFromArrays(obj) { extractPrimaryText(it) }
    return fromArray?.takeIf { it.isNotBlank() }
}

private fun extractSecondaryText(obj: JsonObject): String? {
    val direct = obj.firstNonBlank(SECONDARY_TEXT_KEYS)
    if (direct != null) return direct
    for (nestedKey in NESTED_TEXT_KEYS) {
        obj[nestedKey]?.asJsonObjectOrNull()?.let { nested ->
            val value = extractSecondaryText(nested)
            if (!value.isNullOrBlank()) return value
        }
    }
    val fromArray = firstFromArrays(obj) { extractSecondaryText(it) }
    return fromArray?.takeIf { it.isNotBlank() }
}

private fun extractIconKey(obj: JsonObject): String? {
    val direct = obj.firstNonBlank(ICON_TEXT_KEYS)
    if (!direct.isNullOrBlank()) return direct
    for (nestedKey in ICON_OBJECT_KEYS) {
        obj[nestedKey]?.asJsonObjectOrNull()?.let { nested ->
            val nestedValue = extractIconKey(nested)
            if (!nestedValue.isNullOrBlank()) return nestedValue
        }
    }
    val fromArray = firstFromArrays(obj) { extractIconKey(it) }
    return fromArray?.takeIf { it.isNotBlank() }
}

private fun JsonObject.firstNonBlank(keys: Array<String>): String? {
    for (key in keys) {
        val value = (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.let { element -> if (element is kotlinx.serialization.json.JsonNull) "null" else element.content }
        if (!value.isNullOrBlank()) return value
    }
    return null
}

private fun <T> firstFromArrays(
    obj: JsonObject,
    extractor: (JsonObject) -> T?,
): T? {
    for (arrayKey in ARRAY_KEYS) {
        val arr = obj[arrayKey] as? JsonArray ?: continue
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
        val child = array.getOrNull(index)?.asJsonObjectOrNull() ?: continue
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
