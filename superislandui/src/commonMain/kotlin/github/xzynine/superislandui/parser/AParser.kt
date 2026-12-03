package github.xzynine.superislandui.parser

import github.xzynine.superislandui.floating.smallisland.left.AComponent
import github.xzynine.superislandui.floating.smallisland.left.AImageText1
import github.xzynine.superislandui.floating.smallisland.left.AImageText5
import github.xzynine.superislandui.json.optBooleanOr
import github.xzynine.superislandui.json.optIntOr
import github.xzynine.superislandui.json.optObjectOrNull
import github.xzynine.superislandui.json.optStringOr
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
    val left = bigIsland?.optObjectOrNull("imageTextInfoLeft") ?: return null
    val type = left.optIntOr("type", 0)

    return when (type) {
        1 -> {
            val textInfo = left.optObjectOrNull("textInfo")
            val title = textInfo?.optStringOr("title", "")?.takeIf { it.isNotBlank() }
            val content = textInfo?.optStringOr("content", "")?.takeIf { it.isNotBlank() }
            val narrowFont = textInfo?.optBooleanOr("narrowFont", false) ?: false
            val showHighlightColor = textInfo?.optBooleanOr("showHighlightColor", false) ?: false

            // picInfo.type 的取值（1 应用图标 / 2 中等图 / 3 大图 / 4 静态图标）只影响素材语义，
            // 不参与能否解析的判定：模板表格与示例 JSON 的同字段取值并不一致
            val picInfo = left.optObjectOrNull("picInfo")
            val picRaw = picInfo?.optStringOr("pic", "")?.takeIf { it.isNotBlank() }
            val picKey = resolvePicKey(picRaw, picFunction, aodPic)

            AImageText1(
                title = title,
                content = content,
                narrowFont = narrowFont,
                showHighlightColor = showHighlightColor,
                picKey = picKey,
            )
        }
        5 -> {
            val textInfo = left.optObjectOrNull("textInfo")
            val title = textInfo?.optStringOr("title", "")?.takeIf { it.isNotBlank() }
            val content = textInfo?.optStringOr("content", "")?.takeIf { it.isNotBlank() }
            val showHighlightColor = textInfo?.optBooleanOr("showHighlightColor", false) ?: false

            val picInfo = left.optObjectOrNull("picInfo")
            val picRaw = picInfo?.optStringOr("pic", "")?.takeIf { it.isNotBlank() }
            val picKey = resolvePicKey(picRaw, picFunction, aodPic)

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
