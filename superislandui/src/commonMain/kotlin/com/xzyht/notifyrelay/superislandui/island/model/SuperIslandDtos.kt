package com.xzyht.notifyrelay.superislandui.island.model

import com.xzyht.notifyrelay.superislandui.island.model.component.ActionInfo
import com.xzyht.notifyrelay.superislandui.island.model.component.AnimIconInfo
import com.xzyht.notifyrelay.superislandui.island.model.component.AnimTextInfo
import com.xzyht.notifyrelay.superislandui.island.model.component.MultiProgressInfo
import com.xzyht.notifyrelay.superislandui.island.model.component.ProgressInfo
import com.xzyht.notifyrelay.superislandui.island.model.component.TextButton
import com.xzyht.notifyrelay.superislandui.island.model.component.TimerInfo
import com.xzyht.notifyrelay.superislandui.island.model.core.BgInfo
import com.xzyht.notifyrelay.superislandui.island.model.core.ShareData
import com.xzyht.notifyrelay.superislandui.island.model.template.IconTextAnimIcon
import com.xzyht.notifyrelay.superislandui.island.model.template.IconTextInfo
import com.xzyht.notifyrelay.superislandui.island.model.template.PicInfo
import com.xzyht.notifyrelay.superislandui.island.model.template.TextColors
import com.xzyht.notifyrelay.superislandui.island.model.template.parseTextColors
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.serializer

/** 按 DTO 解码 JSON 对象；非对象返回 null。 */
internal inline fun <reified T> JsonElement?.decodeObjectOrNull(): T? {
    if (this !is JsonObject) return null
    return runCatching { superIslandJson.decodeFromJsonElement(serializer<T>(), this) }.getOrNull()
}

/** 按 DTO 解码 JSON 数组，跳过非对象元素；非数组返回 null。 */
internal inline fun <reified T> JsonElement?.decodeObjectListOrNull(): List<T>? {
    if (this !is JsonArray) return null
    return mapNotNull { element ->
        if (element is JsonObject) {
            runCatching { superIslandJson.decodeFromJsonElement(serializer<T>(), element) }.getOrNull()
        } else {
            null
        }
    }
}

internal fun JsonElement?.asJsonObjectOrNull(): JsonObject? = this as? JsonObject

@Serializable
internal data class TimerInfoDto(
    @Serializable(with = LooseIntSerializer::class) val timerType: Int? = null,
    @Serializable(with = LooseLongSerializer::class) val timerWhen: Long? = null,
    @Serializable(with = LooseLongSerializer::class) val timerTotal: Long? = null,
    @Serializable(with = LooseLongSerializer::class) val timerSystemCurrent: Long? = null,
) {
    fun toModel(): TimerInfo =
        TimerInfo(
            timerType = timerType ?: 0,
            timerWhen = timerWhen ?: 0L,
            timerTotal = timerTotal ?: 0L,
            timerSystemCurrent = timerSystemCurrent ?: 0L,
        )
}

@Serializable
internal data class ProgressInfoDto(
    @Serializable(with = LooseIntSerializer::class) val progress: Int? = null,
    @Serializable(with = LooseStringSerializer::class) val colorProgress: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorProgressEnd: String = "",
    @Serializable(with = LooseStringSerializer::class) val picForward: String = "",
    @Serializable(with = LooseStringSerializer::class) val picMiddle: String = "",
    @Serializable(with = LooseStringSerializer::class) val picMiddleUnselected: String = "",
    @Serializable(with = LooseStringSerializer::class) val picEnd: String = "",
    @Serializable(with = LooseStringSerializer::class) val picEndUnselected: String = "",
    @Serializable(with = LooseBooleanSerializer::class) val isCCW: Boolean? = null,
    @Serializable(with = LooseBooleanSerializer::class) val isAutoProgress: Boolean? = null,
) {
    fun toModel(): ProgressInfo =
        ProgressInfo(
            progress = progress ?: 0,
            colorProgress = colorProgress.takeIf { it.isNotEmpty() },
            colorProgressEnd = colorProgressEnd.takeIf { it.isNotEmpty() },
            picForward = picForward.takeIf { it.isNotEmpty() },
            picMiddle = picMiddle.takeIf { it.isNotEmpty() },
            picMiddleUnselected = picMiddleUnselected.takeIf { it.isNotEmpty() },
            picEnd = picEnd.takeIf { it.isNotEmpty() },
            picEndUnselected = picEndUnselected.takeIf { it.isNotEmpty() },
            isCCW = isCCW ?: false,
            isAutoProgress = isAutoProgress ?: false,
        )
}

@Serializable
internal data class ActionInfoDto(
    @Serializable(with = LooseStringSerializer::class) val action: String = "",
    @Serializable(with = LooseStringSerializer::class) val actionIcon: String = "",
    @Serializable(with = LooseStringSerializer::class) val actionIconDark: String = "",
    @Serializable(with = LooseStringSerializer::class) val actionTitle: String = "",
    @Serializable(with = LooseStringSerializer::class) val actionTitleColor: String = "",
    @Serializable(with = LooseStringSerializer::class) val actionTitleColorDark: String = "",
    @Serializable(with = LooseStringSerializer::class) val actionBgColor: String = "",
    @Serializable(with = LooseStringSerializer::class) val actionBgColorDark: String = "",
    @Serializable(with = LooseStringSerializer::class) val actionBgPressColor: String = "",
    @Serializable(with = LooseStringSerializer::class) val actionBgPressColorDark: String = "",
    @Serializable(with = LooseIntSerializer::class) val actionIntentType: Int? = null,
    @Serializable(with = LooseStringSerializer::class) val actionIntent: String = "",
    @Serializable(with = LooseBooleanSerializer::class) val clickWithCollapse: Boolean? = null,
    @Serializable(with = LooseIntSerializer::class) val type: Int? = null,
    val progressInfo: JsonElement? = null,
) {
    fun toModel(): ActionInfo =
        ActionInfo(
            action = action.takeIf { it.isNotEmpty() },
            actionIcon = actionIcon.takeIf { it.isNotEmpty() },
            actionIconDark = actionIconDark.takeIf { it.isNotEmpty() },
            actionTitle = actionTitle.takeIf { it.isNotEmpty() },
            actionTitleColor = actionTitleColor.takeIf { it.isNotEmpty() },
            actionTitleColorDark = actionTitleColorDark.takeIf { it.isNotEmpty() },
            actionBgColor = actionBgColor.takeIf { it.isNotEmpty() },
            actionBgColorDark = actionBgColorDark.takeIf { it.isNotEmpty() },
            actionBgPressColor = actionBgPressColor.takeIf { it.isNotEmpty() },
            actionBgPressColorDark = actionBgPressColorDark.takeIf { it.isNotEmpty() },
            actionIntentType = actionIntentType?.takeIf { it != -1 },
            actionIntent = actionIntent.takeIf { it.isNotEmpty() },
            clickWithCollapse = clickWithCollapse ?: false,
            type = type?.takeIf { it != -1 },
            progressInfo = progressInfo.decodeObjectOrNull<ProgressInfoDto>()?.toModel(),
        )
}

@Serializable
internal data class MultiProgressInfoDto(
    @Serializable(with = LooseStringSerializer::class) val title: String = "",
    @Serializable(with = LooseIntSerializer::class) val progress: Int? = null,
    @Serializable(with = LooseStringSerializer::class) val color: String = "",
    @Serializable(with = LooseIntSerializer::class) val points: Int? = null,
    @Serializable(with = LooseStringSerializer::class) val picForward: String = "",
    @Serializable(with = LooseStringSerializer::class) val picForwardWait: String = "",
    @Serializable(with = LooseStringSerializer::class) val picForwardBox: String = "",
    @Serializable(with = LooseStringSerializer::class) val picMiddle: String = "",
    @Serializable(with = LooseStringSerializer::class) val picMiddleUnselected: String = "",
    @Serializable(with = LooseStringSerializer::class) val picMiddelUnselected: String = "",
    @Serializable(with = LooseStringSerializer::class) val picEnd: String = "",
    @Serializable(with = LooseStringSerializer::class) val picEndUnselected: String = "",
) {
    fun toModel(): MultiProgressInfo {
        val middleUnselected =
            sequenceOf(
                picMiddleUnselected,
                picMiddelUnselected,
            ).firstOrNull { it.isNotEmpty() }
        return MultiProgressInfo(
            title = title,
            progress = progress ?: 0,
            color = color.takeIf { it.isNotEmpty() },
            points = points?.takeIf { it != -1 },
            picForward = picForward.takeIf { it.isNotEmpty() },
            picForwardWait = picForwardWait.takeIf { it.isNotEmpty() },
            picForwardBox = picForwardBox.takeIf { it.isNotEmpty() },
            picMiddle = picMiddle.takeIf { it.isNotEmpty() },
            picMiddleUnselected = middleUnselected,
            picEnd = picEnd.takeIf { it.isNotEmpty() },
            picEndUnselected = picEndUnselected.takeIf { it.isNotEmpty() },
        )
    }
}

@Serializable
internal data class TextButtonDto(
    val actions: JsonElement? = null,
) {
    fun toModel(): TextButton = TextButton(actions = actions.decodeObjectListOrNull<ActionInfoDto>()?.map { it.toModel() } ?: emptyList())
}

@Serializable
internal data class AnimIconDto(
    @Serializable(with = LooseIntSerializer::class) val type: Int? = null,
    @Serializable(with = LooseStringSerializer::class) val src: String = "",
    @Serializable(with = LooseStringSerializer::class) val srcDark: String = "",
)

@Serializable
internal data class AnimTextInfoDto(
    val animIconInfo: JsonElement? = null,
    @Serializable(with = LooseStringSerializer::class) val title: String = "",
    @Serializable(with = LooseStringSerializer::class) val content: String = "",
    val timerInfo: JsonElement? = null,
) {
    fun toModel(json: JsonObject): AnimTextInfo? {
        val iconDto = animIconInfo.decodeObjectOrNull<AnimIconDto>() ?: return null
        val src = iconDto.src.takeIf { it.isNotBlank() } ?: return null
        val title = title.takeIf { it.isNotBlank() }
        val tInfo = timerInfo.decodeObjectOrNull<TimerInfoDto>()?.toModel()
        if (title.isNullOrBlank() && tInfo == null) return null
        val colors = parseTextColors(json)
        return AnimTextInfo(
            icon = AnimIconInfo(type = iconDto.type ?: 0, src = src, srcDark = iconDto.srcDark.takeIf { it.isNotBlank() }),
            title = title,
            content = content.takeIf { it.isNotBlank() },
            timerInfo = tInfo,
            colorTitle = colors.title,
            colorTitleDark = colors.titleDark,
            colorContent = colors.content,
            colorContentDark = colors.contentDark,
        )
    }
}

@Serializable
internal data class TextColorsDto(
    @Serializable(with = LooseStringSerializer::class) val colorTitle: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorTitleDark: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorContent: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorContentDark: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorSubContent: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorSubContentDark: String = "",
) {
    fun toModel(): TextColors =
        TextColors(
            title = colorTitle.takeIf { it.isNotEmpty() },
            titleDark = colorTitleDark.takeIf { it.isNotEmpty() },
            content = colorContent.takeIf { it.isNotEmpty() },
            contentDark = colorContentDark.takeIf { it.isNotEmpty() },
            subContent = colorSubContent.takeIf { it.isNotEmpty() },
            subContentDark = colorSubContentDark.takeIf { it.isNotEmpty() },
        )
}

@Serializable
internal data class BaseInfoDto(
    @Serializable(with = LooseIntSerializer::class) val type: Int? = null,
    @Serializable(with = LooseStringSerializer::class) val title: String = "",
    @Serializable(with = LooseStringSerializer::class) val subTitle: String = "",
    @Serializable(with = LooseStringSerializer::class) val extraTitle: String = "",
    @Serializable(with = LooseStringSerializer::class) val specialTitle: String = "",
    @Serializable(with = LooseStringSerializer::class) val content: String = "",
    @Serializable(with = LooseStringSerializer::class) val subContent: String = "",
    @Serializable(with = LooseStringSerializer::class) val picFunction: String = "",
    @Serializable(with = LooseStringSerializer::class) val picFunctionDark: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorTitle: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorTitleDark: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorSubTitle: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorSubTitleDark: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorExtraTitle: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorExtraTitleDark: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorSpecialTitle: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorSpecialTitleDark: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorSpecialBg: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorSpecialBgDark: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorContent: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorContentDark: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorSubContentDark: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorSubContent: String = "",
    @Serializable(with = LooseBooleanSerializer::class) val showDivider: Boolean? = null,
    @Serializable(with = LooseBooleanSerializer::class) val showContentDivider: Boolean? = null,
) {
    fun toModel(): com.xzyht.notifyrelay.superislandui.island.model.template.BaseInfo =
        com.xzyht.notifyrelay.superislandui.island.model.template.BaseInfo(
            type = type ?: 1,
            title = title.takeIf { it.isNotEmpty() },
            subTitle = subTitle.takeIf { it.isNotEmpty() },
            extraTitle = extraTitle.takeIf { it.isNotEmpty() },
            specialTitle = specialTitle.takeIf { it.isNotEmpty() },
            content = content.takeIf { it.isNotEmpty() },
            subContent = subContent.takeIf { it.isNotEmpty() },
            picFunction = picFunction.takeIf { it.isNotEmpty() },
            picFunctionDark = picFunctionDark.takeIf { it.isNotEmpty() },
            colorTitle = colorTitle.takeIf { it.isNotEmpty() },
            colorTitleDark = colorTitleDark.takeIf { it.isNotEmpty() },
            colorSubTitle = colorSubTitle.takeIf { it.isNotEmpty() },
            colorSubTitleDark = colorSubTitleDark.takeIf { it.isNotEmpty() },
            colorExtraTitle = colorExtraTitle.takeIf { it.isNotEmpty() },
            colorExtraTitleDark = colorExtraTitleDark.takeIf { it.isNotEmpty() },
            colorSpecialTitle = colorSpecialTitle.takeIf { it.isNotEmpty() },
            colorSpecialTitleDark = colorSpecialTitleDark.takeIf { it.isNotEmpty() },
            colorSpecialBg = colorSpecialBg.takeIf { it.isNotEmpty() },
            colorSpecialBgDark = colorSpecialBgDark.takeIf { it.isNotEmpty() },
            colorContent = colorContent.takeIf { it.isNotEmpty() },
            colorContentDark = colorContentDark.takeIf { it.isNotEmpty() },
            colorSubContent = colorSubContent.takeIf { it.isNotEmpty() },
            colorSubContentDark = colorSubContentDark.takeIf { it.isNotEmpty() },
            showDivider = showDivider ?: false,
            showContentDivider = showContentDivider ?: false,
        )
}

@Serializable
internal data class ChatInfoDto(
    @Serializable(with = LooseStringSerializer::class) val picProfile: String = "",
    @Serializable(with = LooseStringSerializer::class) val picProfileDark: String = "",
    @Serializable(with = LooseStringSerializer::class) val appIconPkg: String = "",
    @Serializable(with = LooseStringSerializer::class) val title: String = "",
    @Serializable(with = LooseStringSerializer::class) val content: String = "",
    val timerInfo: JsonElement? = null,
) {
    fun toModel(json: JsonObject): com.xzyht.notifyrelay.superislandui.island.model.template.ChatInfo {
        val colors = parseTextColors(json)
        return com.xzyht.notifyrelay.superislandui.island.model.template.ChatInfo(
            picProfile = picProfile.takeIf { it.isNotEmpty() },
            picProfileDark = picProfileDark.takeIf { it.isNotEmpty() },
            appIconPkg = appIconPkg.takeIf { it.isNotEmpty() },
            title = title.takeIf { it.isNotEmpty() },
            content = content.takeIf { it.isNotEmpty() },
            timerInfo = timerInfo.decodeObjectOrNull<TimerInfoDto>()?.toModel(),
            colorTitle = colors.title,
            colorTitleDark = colors.titleDark,
            colorContent = colors.content,
            colorContentDark = colors.contentDark,
        )
    }
}

@Serializable
internal data class HighlightInfoDto(
    @Serializable(with = LooseStringSerializer::class) val title: String = "",
    val timerInfo: JsonElement? = null,
    @Serializable(with = LooseStringSerializer::class) val content: String = "",
    @Serializable(with = LooseStringSerializer::class) val picFunction: String = "",
    @Serializable(with = LooseStringSerializer::class) val picFunctionDark: String = "",
    @Serializable(with = LooseStringSerializer::class) val subContent: String = "",
    @Serializable(with = LooseIntSerializer::class) val type: Int? = null,
    @Serializable(with = LooseStringSerializer::class) val bigImageLeft: String = "",
    @Serializable(with = LooseStringSerializer::class) val bigImageRight: String = "",
    @Serializable(with = LooseBooleanSerializer::class) val iconOnly: Boolean? = null,
) {
    fun toModel(json: JsonObject): com.xzyht.notifyrelay.superislandui.island.model.template.HighlightInfo =
        com.xzyht.notifyrelay.superislandui.island.model.template.HighlightInfo(
            title = title.takeIf { it.isNotEmpty() },
            timerInfo = timerInfo.decodeObjectOrNull<TimerInfoDto>()?.toModel(),
            content = content.takeIf { it.isNotEmpty() },
            picFunction = picFunction.takeIf { it.isNotEmpty() },
            picFunctionDark = picFunctionDark.takeIf { it.isNotEmpty() },
            subContent = subContent.takeIf { it.isNotEmpty() },
            type = type?.takeIf { it != -1 },
            colors = parseTextColors(json),
            bigImageLeft = bigImageLeft.takeIf { it.isNotEmpty() },
            bigImageRight = bigImageRight.takeIf { it.isNotEmpty() },
            iconOnly = iconOnly ?: false,
        )
}

@Serializable
internal data class HighlightInfoV3Dto(
    @Serializable(with = LooseStringSerializer::class) val primaryText: String = "",
    @Serializable(with = LooseStringSerializer::class) val secondaryText: String = "",
    @Serializable(with = LooseBooleanSerializer::class) val showSecondaryLine: Boolean? = null,
    @Serializable(with = LooseStringSerializer::class) val highLightText: String = "",
    @Serializable(with = LooseStringSerializer::class) val primaryColor: String = "",
    @Serializable(with = LooseStringSerializer::class) val secondaryColor: String = "",
    @Serializable(with = LooseStringSerializer::class) val highLightTextColor: String = "",
    @Serializable(with = LooseStringSerializer::class) val highLightbgColor: String = "",
    @Serializable(with = LooseStringSerializer::class) val primaryColorDark: String = "",
    @Serializable(with = LooseStringSerializer::class) val secondaryColorDark: String = "",
    @Serializable(with = LooseStringSerializer::class) val highLightTextColorDark: String = "",
    @Serializable(with = LooseStringSerializer::class) val highLightbgColorDark: String = "",
    val actionInfo: JsonElement? = null,
) {
    fun toModel(): com.xzyht.notifyrelay.superislandui.island.model.template.HighlightInfoV3 =
        com.xzyht.notifyrelay.superislandui.island.model.template.HighlightInfoV3(
            primaryText = primaryText.takeIf { it.isNotEmpty() },
            secondaryText = secondaryText.takeIf { it.isNotEmpty() },
            showSecondaryLine = showSecondaryLine ?: false,
            highLightText = highLightText.takeIf { it.isNotEmpty() },
            primaryColor = primaryColor.takeIf { it.isNotEmpty() },
            secondaryColor = secondaryColor.takeIf { it.isNotEmpty() },
            highLightTextColor = highLightTextColor.takeIf { it.isNotEmpty() },
            highLightbgColor = highLightbgColor.takeIf { it.isNotEmpty() },
            primaryColorDark = primaryColorDark.takeIf { it.isNotEmpty() },
            secondaryColorDark = secondaryColorDark.takeIf { it.isNotEmpty() },
            highLightTextColorDark = highLightTextColorDark.takeIf { it.isNotEmpty() },
            highLightbgColorDark = highLightbgColorDark.takeIf { it.isNotEmpty() },
            actionInfo = actionInfo.decodeObjectOrNull<ActionInfoDto>()?.toModel(),
        )
}

@Serializable
internal data class HintInfoDto(
    @Serializable(with = LooseIntSerializer::class) val type: Int? = null,
    @Serializable(with = LooseStringSerializer::class) val title: String = "",
    val timerInfo: JsonElement? = null,
    @Serializable(with = LooseStringSerializer::class) val subTitle: String = "",
    @Serializable(with = LooseStringSerializer::class) val content: String = "",
    @Serializable(with = LooseStringSerializer::class) val subContent: String = "",
    @Serializable(with = LooseStringSerializer::class) val picContent: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorSubTitle: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorSubTitleDark: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorContentBg: String = "",
    val actionInfo: JsonElement? = null,
) {
    fun toModel(json: JsonObject): com.xzyht.notifyrelay.superislandui.island.model.template.HintInfo {
        val colors = parseTextColors(json)
        return com.xzyht.notifyrelay.superislandui.island.model.template.HintInfo(
            type = type ?: 1,
            title = title.takeIf { it.isNotEmpty() },
            timerInfo = timerInfo.decodeObjectOrNull<TimerInfoDto>()?.toModel(),
            subTitle = subTitle.takeIf { it.isNotEmpty() },
            content = content.takeIf { it.isNotEmpty() },
            subContent = subContent.takeIf { it.isNotEmpty() },
            picContent = picContent.takeIf { it.isNotEmpty() },
            colorTitle = colors.title,
            colorTitleDark = colors.titleDark,
            colorSubTitle = colorSubTitle.takeIf { it.isNotEmpty() },
            colorSubTitleDark = colorSubTitleDark.takeIf { it.isNotEmpty() },
            colorContent = colors.content,
            colorContentDark = colors.contentDark,
            colorSubContent = colors.subContent,
            colorSubContentDark = colors.subContentDark,
            colorContentBg = colorContentBg.takeIf { it.isNotEmpty() },
            actionInfo = actionInfo.decodeObjectOrNull<ActionInfoDto>()?.toModel(),
        )
    }
}

@Serializable
internal data class IconTextInfoDto(
    val animIconInfo: JsonElement? = null,
    @Serializable(with = LooseStringSerializer::class) val title: String = "",
    @Serializable(with = LooseStringSerializer::class) val content: String = "",
    @Serializable(with = LooseStringSerializer::class) val subContent: String = "",
    @Serializable(with = LooseStringSerializer::class) val subTitle: String = "",
    @Serializable(with = LooseStringSerializer::class) val tip: String = "",
    @Serializable(with = LooseStringSerializer::class) val desc: String = "",
    @Serializable(with = LooseStringSerializer::class) val description: String = "",
    @Serializable(with = LooseStringSerializer::class) val titleColor: String = "",
    @Serializable(with = LooseStringSerializer::class) val contentColor: String = "",
    @Serializable(with = LooseStringSerializer::class) val subtitleColor: String = "",
) {
    fun toModel(json: JsonObject): IconTextInfo =
        IconTextInfo(
            animIconInfo =
                animIconInfo.decodeObjectOrNull<AnimIconDto>()?.let { obj ->
                    IconTextAnimIcon(
                        type = obj.type ?: 0,
                        src = obj.src.takeIf { it.isNotEmpty() },
                        srcDark = obj.srcDark.takeIf { it.isNotEmpty() },
                    )
                },
            title = title.takeIf { it.isNotEmpty() },
            content = content.takeIf { it.isNotEmpty() },
            subContent = subContent.takeIf { it.isNotEmpty() },
            colors = parseTextColors(json),
        )
}

@Serializable
internal data class PicInfoDto(
    @Serializable(with = LooseIntSerializer::class) val type: Int? = null,
    @Serializable(with = LooseStringSerializer::class) val pic: String = "",
    @Serializable(with = LooseStringSerializer::class) val picDark: String = "",
    val actionInfo: JsonElement? = null,
    @Serializable(with = LooseStringSerializer::class) val title: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorTitle: String = "",
) {
    fun toModel(): PicInfo =
        PicInfo(
            type = type ?: 1,
            pic = pic.takeIf { it.isNotEmpty() },
            picDark = picDark.takeIf { it.isNotEmpty() },
            actionInfo = actionInfo.decodeObjectOrNull<ActionInfoDto>()?.toModel(),
            title = title.takeIf { it.isNotEmpty() },
            colorTitle = colorTitle.takeIf { it.isNotEmpty() },
        )
}

@Serializable
internal data class BgInfoDto(
    @Serializable(with = LooseIntSerializer::class) val type: Int? = null,
    @Serializable(with = LooseStringSerializer::class) val picBg: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorBg: String = "",
) {
    fun toModel(): BgInfo? {
        val pic = picBg.takeIf { it.isNotBlank() }
        val color = colorBg.takeIf { it.isNotBlank() }
        if (pic == null && color == null) return null
        return BgInfo(type = type ?: 1, picBg = pic, colorBg = color)
    }
}

@Serializable
internal data class ShareDataDto(
    @Serializable(with = LooseStringSerializer::class) val pic: String = "",
    @Serializable(with = LooseStringSerializer::class) val title: String = "",
    @Serializable(with = LooseStringSerializer::class) val content: String = "",
    @Serializable(with = LooseStringSerializer::class) val shareContent: String = "",
) {
    fun toModel(): ShareData =
        ShareData(
            pic = pic.takeIf { it.isNotBlank() },
            title = title.takeIf { it.isNotBlank() },
            content = content.takeIf { it.isNotBlank() },
            shareContent = shareContent.takeIf { it.isNotBlank() },
        )
}

@Serializable
internal data class TextInfoDto(
    @Serializable(with = LooseStringSerializer::class) val title: String = "",
    @Serializable(with = LooseStringSerializer::class) val content: String = "",
    @Serializable(with = LooseStringSerializer::class) val frontTitle: String = "",
    @Serializable(with = LooseBooleanSerializer::class) val narrowFont: Boolean? = null,
    @Serializable(with = LooseBooleanSerializer::class) val showHighlightColor: Boolean? = null,
)

@Serializable
internal data class PicInfoLiteDto(
    @Serializable(with = LooseIntSerializer::class) val type: Int? = null,
    @Serializable(with = LooseStringSerializer::class) val pic: String = "",
)

@Serializable
internal data class ImageTextInfoDto(
    @Serializable(with = LooseIntSerializer::class) val type: Int? = null,
    val textInfo: JsonElement? = null,
    val picInfo: JsonElement? = null,
)

@Serializable
internal data class FixedWidthDigitInfoDto(
    @Serializable(with = LooseStringSerializer::class) val digit: String = "",
    @Serializable(with = LooseStringSerializer::class) val content: String = "",
    @Serializable(with = LooseBooleanSerializer::class) val showHighlightColor: Boolean? = null,
)

@Serializable
internal data class SameWidthDigitInfoDto(
    @Serializable(with = LooseStringSerializer::class) val digit: String = "",
    val timerInfo: JsonElement? = null,
    val timer: JsonElement? = null,
    @Serializable(with = LooseStringSerializer::class) val content: String = "",
    @Serializable(with = LooseBooleanSerializer::class) val showHighlightColor: Boolean? = null,
)

@Serializable
internal data class ProgressTextLiteDto(
    @Serializable(with = LooseIntSerializer::class) val progress: Int? = null,
    @Serializable(with = LooseStringSerializer::class) val colorReach: String = "",
    @Serializable(with = LooseStringSerializer::class) val colorUnReach: String = "",
    @Serializable(with = LooseBooleanSerializer::class) val isCCW: Boolean? = null,
)

@Serializable
internal data class ProgressTextInfoDto(
    val textInfo: JsonElement? = null,
    val progressInfo: JsonElement? = null,
    val picInfo: JsonElement? = null,
)

@Serializable
internal data class BigIslandAreaDto(
    val imageTextInfoLeft: JsonElement? = null,
    val imageTextInfoRight: JsonElement? = null,
    val textInfo: JsonElement? = null,
    val iconTextInfo: JsonElement? = null,
    @Serializable(with = LooseStringSerializer::class) val title: String = "",
    @Serializable(with = LooseStringSerializer::class) val primaryText: String = "",
    @Serializable(with = LooseStringSerializer::class) val frontTitle: String = "",
    @Serializable(with = LooseStringSerializer::class) val mainText: String = "",
    @Serializable(with = LooseStringSerializer::class) val mainTitle: String = "",
    @Serializable(with = LooseStringSerializer::class) val largeText: String = "",
    @Serializable(with = LooseStringSerializer::class) val bigText: String = "",
    @Serializable(with = LooseStringSerializer::class) val text: String = "",
    @Serializable(with = LooseStringSerializer::class) val content: String = "",
    @Serializable(with = LooseStringSerializer::class) val secondaryText: String = "",
    @Serializable(with = LooseStringSerializer::class) val subTitle: String = "",
    @Serializable(with = LooseStringSerializer::class) val subContent: String = "",
    @Serializable(with = LooseStringSerializer::class) val afterText: String = "",
    @Serializable(with = LooseStringSerializer::class) val tailText: String = "",
)

@Serializable
internal data class SmallIslandCombineDto(
    val picInfo: JsonElement? = null,
    val progressInfo: JsonElement? = null,
    val smallPicInfo: JsonElement? = null,
)

@Serializable
internal data class ParamIslandDto(
    val smallIslandArea: JsonElement? = null,
    val smallIsland: JsonElement? = null,
    val bigIslandArea: JsonElement? = null,
    val bigIsland: JsonElement? = null,
    @Serializable(with = LooseStringSerializer::class) val highlightColor: String = "",
    @Serializable(with = LooseIntSerializer::class) val islandProperty: Int? = null,
    @Serializable(with = LooseIntSerializer::class) val islandTimeout: Int? = null,
    @Serializable(with = LooseBooleanSerializer::class) val dismissIsland: Boolean? = null,
    @Serializable(with = LooseBooleanSerializer::class) val islandOrder: Boolean? = null,
    val shareData: JsonElement? = null,
)

@Serializable
internal data class CoverInfoDto(
    @Serializable(with = LooseStringSerializer::class) val picCover: String = "",
    @Serializable(with = LooseStringSerializer::class) val title: String = "",
    @Serializable(with = LooseStringSerializer::class) val content: String = "",
    @Serializable(with = LooseStringSerializer::class) val subContent: String = "",
)

@Serializable
internal data class ExtraInfoDto(
    @Serializable(with = LooseStringSerializer::class) val carType: String = "",
    @Serializable(with = LooseStringSerializer::class) val carColor: String = "",
)

@Serializable
internal data class ParamV2Dto(
    val animTextInfo: JsonElement? = null,
    val highlightInfo: JsonElement? = null,
    val baseInfo: JsonElement? = null,
    val chatInfo: JsonElement? = null,
    val picInfo: JsonElement? = null,
    val progressInfo: JsonElement? = null,
    val multiProgressInfo: JsonElement? = null,
    val actions: JsonElement? = null,
    val hintInfo: JsonElement? = null,
    val textButton: JsonElement? = null,
    val iconTextInfo: JsonElement? = null,
    val coverInfo: JsonElement? = null,
    val highlightInfoV3: JsonElement? = null,
    val param_island: JsonElement? = null,
    val paramIsland: JsonElement? = null,
    val islandParam: JsonElement? = null,
    val bgInfo: JsonElement? = null,
    val extraInfo: JsonElement? = null,
    @Serializable(with = LooseStringSerializer::class) val business: String = "",
    @Serializable(with = LooseStringSerializer::class) val aodPic: String = "",
    @Serializable(with = LooseStringSerializer::class) val picFunction: String = "",
    @Serializable(with = LooseIntSerializer::class) val protocol: Int? = null,
    @Serializable(with = LooseBooleanSerializer::class) val islandFirstFloat: Boolean? = null,
    @Serializable(with = LooseBooleanSerializer::class) val enableFloat: Boolean? = null,
    @Serializable(with = LooseBooleanSerializer::class) val updatable: Boolean? = null,
    @Serializable(with = LooseIntSerializer::class) val timeout: Int? = null,
    @Serializable(with = LooseStringSerializer::class) val aodTitle: String = "",
    @Serializable(with = LooseStringSerializer::class) val ticker: String = "",
    @Serializable(with = LooseStringSerializer::class) val tickerPic: String = "",
    @Serializable(with = LooseStringSerializer::class) val orderId: String = "",
    @Serializable(with = LooseLongSerializer::class) val sequence: Long? = null,
    @Serializable(with = LooseStringSerializer::class) val reopen: String = "",
    @Serializable(with = LooseBooleanSerializer::class) val cancel: Boolean? = null,
)

/** 由已取得的 JSON 对象反序列化 DTO；调用方保证对象非空，解析失败抛出异常。 */
internal inline fun <reified T> decodeObject(json: JsonObject): T = superIslandJson.decodeFromJsonElement(serializer<T>(), json)
