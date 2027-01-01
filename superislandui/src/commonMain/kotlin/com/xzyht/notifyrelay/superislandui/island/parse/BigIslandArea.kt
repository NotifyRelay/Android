package com.xzyht.notifyrelay.superislandui.island.parse

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.superislandui.island.model.BigIslandAreaDto
import com.xzyht.notifyrelay.superislandui.island.model.PicInfoLiteDto
import com.xzyht.notifyrelay.superislandui.island.model.TextInfoDto
import com.xzyht.notifyrelay.superislandui.island.model.asJsonObjectOrNull
import com.xzyht.notifyrelay.superislandui.island.model.decodeObjectOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/**
 * 集中解析和承载 "bigIslandArea"（超级岛的摘要 / 收起态）相关的数据结构与工具函数。
 * 其他模块请使用 parseBigIslandArea(...) 获取统一的 BigIslandArea 对象。
 */
data class BigIslandArea(
    val primaryText: String? = null,
    val secondaryText: String? = null,
    val leftImage: String? = null,
    val rightImage: String? = null,
    val verificationCode: String? = null,
    val isVerificationCode: Boolean = false,
    val aComponent: AComponent? = null,
    val bComponent: BComponent? = null,
)

fun parseBigIslandArea(
    json: JsonObject?,
    picFunction: String? = null,
    aodPic: String? = null,
): BigIslandArea? {
    if (json == null) return null
    val dto = json.decodeObjectOrNull<BigIslandAreaDto>() ?: BigIslandAreaDto()

    val left = dto.imageTextInfoLeft?.asJsonObjectOrNull()
    val right = dto.imageTextInfoRight?.asJsonObjectOrNull()
    val leftPic =
        left
            ?.get("picInfo")
            ?.asJsonObjectOrNull()
            ?.decodeObjectOrNull<PicInfoLiteDto>()
            ?.pic
            ?.takeIf { it.isNotBlank() }
    val rightPic =
        right
            ?.get("picInfo")
            ?.asJsonObjectOrNull()
            ?.decodeObjectOrNull<PicInfoLiteDto>()
            ?.pic
            ?.takeIf { it.isNotBlank() }

    // 解析验证码逻辑
    var isVerCode = false
    var verCode: String? = null
    val leftTextInfo = left?.get("textInfo")?.asJsonObjectOrNull()
    if (leftTextInfo != null) {
        val ti = leftTextInfo.decodeObjectOrNull<TextInfoDto>() ?: TextInfoDto()
        val title = ti.title
        val highlight = ti.showHighlightColor ?: false
        Logger.d("BigIslandArea", "解析验证码检查: highlight=$highlight")
        if (highlight && (title == "验证码" || title.contains("验证码"))) {
            isVerCode = true
            // 尝试从 textInfo 中提取验证码
            verCode =
                json
                    .get("textInfo")
                    ?.asJsonObjectOrNull()
                    ?.decodeObjectOrNull<TextInfoDto>()
                    ?.title ?: ""
            val codeLength = verCode.length
            Logger.d("BigIslandArea", "识别到验证码: ${codeLength}位")
        }
    } else {
        Logger.d("BigIslandArea", "imageTextInfoLeft 或 textInfo 为空")
    }

    val primary =
        firstNonBlank(
            dto.title,
            dto.primaryText,
            dto.frontTitle,
            dto.mainText,
            dto.mainTitle,
            dto.largeText,
            dto.bigText,
            dto.text,
        )

    val secondary =
        firstNonBlank(
            dto.content,
            dto.secondaryText,
            dto.subTitle,
            dto.subContent,
            dto.afterText,
            dto.tailText,
        )

    // 如果 primary/secondary 为 null，尝试在嵌套对象或数组里查找（有限的递归深度，避免复杂依赖）
    val finalPrimary = primary ?: nestedFirstString(json, arrayOf("textInfo", "iconTextInfo", "imageTextInfoLeft", "imageTextInfoRight"))
    val finalSecondary = secondary ?: nestedFirstString(json, arrayOf("textInfo", "iconTextInfo", "imageTextInfoLeft", "imageTextInfoRight"))

    // 如果是验证码但没有提取到独立字段，尝试使用 primaryText
    if (isVerCode && verCode.isNullOrBlank()) {
        verCode = finalPrimary
    }

    // 解析 A/B 区组件
    val aComponent = parseAComponent(json, picFunction, aodPic)
    val bComponent = parseBComponent(json, picFunction, aodPic)

    return BigIslandArea(
        primaryText = finalPrimary,
        secondaryText = finalSecondary,
        leftImage = leftPic,
        rightImage = rightPic,
        verificationCode = verCode,
        isVerificationCode = isVerCode,
        aComponent = aComponent,
        bComponent = bComponent,
    )
}

private fun firstNonBlank(vararg values: String?): String? = values.firstOrNull { !it.isNullOrBlank() }

private fun nestedFirstString(
    obj: JsonObject,
    keys: Array<String>,
): String? {
    for (key in keys) {
        val nested = obj[key]?.asJsonObjectOrNull() ?: continue
        val direct = firstNonBlank(nested.str("title"), nested.str("text"), nested.str("content"), nested.str("primaryText"), nested.str("secondaryText"))
        if (!direct.isNullOrBlank()) return direct
        // 支持数组中的第一项
        val arr = nested["components"] as? JsonArray ?: nested["items"] as? JsonArray
        if (arr != null) {
            for (i in 0 until arr.size) {
                val child = arr.getOrNull(i)?.asJsonObjectOrNull() ?: continue
                val found = nestedFirstString(child, keys)
                if (!found.isNullOrBlank()) return found
            }
        }
    }
    return null
}

private fun JsonObject.str(key: String): String? = (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.content
