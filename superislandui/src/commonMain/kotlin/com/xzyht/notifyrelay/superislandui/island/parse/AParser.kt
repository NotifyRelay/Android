package com.xzyht.notifyrelay.superislandui.island.parse

import com.xzyht.notifyrelay.superislandui.island.model.ImageTextInfoDto
import com.xzyht.notifyrelay.superislandui.island.model.PicInfoLiteDto
import com.xzyht.notifyrelay.superislandui.island.model.TextInfoDto
import com.xzyht.notifyrelay.superislandui.island.model.asJsonObjectOrNull
import com.xzyht.notifyrelay.superislandui.island.model.decodeObjectOrNull
import kotlinx.serialization.json.JsonObject

/**
 * 解析 A区（imageTextInfoLeft）。
 * @param bigIsland 大岛区域 JSON
 * @param picFunction 功能图标键（来自 highlightInfo.picFunction）
 * @param aodPic AOD 图片键
 */
fun parseAComponent(
    bigIsland: JsonObject?,
    picFunction: String? = null,
    aodPic: String? = null,
): AComponent? {
    val left = bigIsland?.get("imageTextInfoLeft")?.asJsonObjectOrNull() ?: return null
    val dto = left.decodeObjectOrNull<ImageTextInfoDto>() ?: ImageTextInfoDto()
    val type = dto.type ?: 0
    val textInfo = dto.textInfo?.asJsonObjectOrNull()?.decodeObjectOrNull<TextInfoDto>() ?: TextInfoDto()
    val title = textInfo.title.takeIf { it.isNotBlank() }
    val content = textInfo.content.takeIf { it.isNotBlank() }
    val narrowFont = textInfo.narrowFont ?: false
    val showHighlightColor = textInfo.showHighlightColor ?: false
    val picRaw =
        dto.picInfo
            ?.asJsonObjectOrNull()
            ?.decodeObjectOrNull<PicInfoLiteDto>()
            ?.pic
            ?.takeIf { it.isNotBlank() }
    val picKey = resolvePicKey(picRaw, picFunction, aodPic)

    return when (type) {
        1 -> {
            AImageText1(
                title = title,
                content = content,
                narrowFont = narrowFont,
                showHighlightColor = showHighlightColor,
                picKey = picKey,
            )
        }
        5 -> {
            // 必填：title 与 picKey。模板表格写 picInfo.type=4，示例 JSON 有其它取值，
            // 不按 type 卡死，能否绘制由 picKey 是否存在决定
            if (title == null || picKey == null) return null
            AImageText5(
                title = title,
                content = content,
                showHighlightColor = showHighlightColor,
                picKey = picKey,
            )
        }
        else -> null
    }
}

/**
 * 解析 picKey 的辅助函数
 * 图标选择优先级：
 * 1. picRaw 字段
 * 2. picFunction（来自 highlightInfo.picFunction）
 * 3. aodPic
 */
private fun resolvePicKey(
    picRaw: String?,
    picFunction: String?,
    aodPic: String?,
): String? =
    when {
        // 优先取载荷自带的图片键：不要求 miui.focus.pic_ 前缀，
        // 前缀只是厂商约定，接收端应当按 pics 里是否存在该 key 决定能否绘制
        picRaw != null -> picRaw
        picFunction != null -> picFunction
        aodPic != null -> aodPic
        else -> null
    }
