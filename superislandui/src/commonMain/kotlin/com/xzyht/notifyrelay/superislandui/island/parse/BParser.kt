package com.xzyht.notifyrelay.superislandui.island.parse

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.superislandui.island.model.FixedWidthDigitInfoDto
import com.xzyht.notifyrelay.superislandui.island.model.ImageTextInfoDto
import com.xzyht.notifyrelay.superislandui.island.model.PicInfoLiteDto
import com.xzyht.notifyrelay.superislandui.island.model.ProgressTextInfoDto
import com.xzyht.notifyrelay.superislandui.island.model.ProgressTextLiteDto
import com.xzyht.notifyrelay.superislandui.island.model.SameWidthDigitInfoDto
import com.xzyht.notifyrelay.superislandui.island.model.TextInfoDto
import com.xzyht.notifyrelay.superislandui.island.model.TimerInfoDto
import com.xzyht.notifyrelay.superislandui.island.model.asJsonObjectOrNull
import com.xzyht.notifyrelay.superislandui.island.model.component.TimerInfo
import com.xzyht.notifyrelay.superislandui.island.model.decodeObject
import com.xzyht.notifyrelay.superislandui.island.model.decodeObjectOrNull
import kotlinx.serialization.json.JsonObject

/**
 * 解析 B区（优先识别 imageTextInfoRight 的 type，其次识别 text/digit/progress/pic）。
 * 若均未命中，返回 BEmpty。
 * @param bigIsland 大岛区域 JSON
 * @param picFunction 功能图标键（来自 highlightInfo.picFunction）
 * @param aodPic AOD 图片键
 */
fun parseBComponent(
    bigIsland: JsonObject?,
    picFunction: String? = null,
    aodPic: String? = null,
): BComponent? {
    val right = bigIsland?.get("imageTextInfoRight")?.asJsonObjectOrNull()
    if (right != null) {
        val dto = right.decodeObjectOrNull<ImageTextInfoDto>() ?: ImageTextInfoDto()
        val type = dto.type ?: 0
        val textInfo = dto.textInfo?.asJsonObjectOrNull()?.decodeObjectOrNull<TextInfoDto>() ?: TextInfoDto()
        val titleText = textInfo.title.takeIf { it.isNotBlank() }
        val contentText = textInfo.content.takeIf { it.isNotBlank() }
        val frontTitle = textInfo.frontTitle.takeIf { it.isNotBlank() }
        val narrowFont = textInfo.narrowFont ?: false
        val showHighlightColor = textInfo.showHighlightColor ?: false

        val picInfo = dto.picInfo?.asJsonObjectOrNull()?.decodeObjectOrNull<PicInfoLiteDto>()
        val picTypeOk = (picInfo?.type ?: 0) == 1
        val picRaw = picInfo?.pic?.takeIf { it.isNotBlank() }
        val picKey: String? = resolvePicKey(picRaw, picFunction, aodPic)

        return when (type) {
            2 -> {
                val title = titleText ?: return BEmpty // 必传
                if (!picTypeOk || picKey == null) return BEmpty // 必传
                BImageText2(
                    frontTitle = frontTitle,
                    title = title,
                    content = contentText,
                    narrowFont = narrowFont,
                    showHighlightColor = showHighlightColor,
                    picKey = picKey,
                )
            }
            3 -> {
                // 图文组件3：模板表格写 type=1，但同节示例 JSON 用 type=2，
                // 两份文档互相矛盾；按「有 pic 即可绘制」处理，不因 type 丢组件
                val title = titleText ?: return BEmpty // 必传
                if (picKey == null) return BEmpty // 必传
                BImageText3(
                    title = title,
                    narrowFont = narrowFont,
                    showHighlightColor = showHighlightColor,
                    picKey = picKey,
                )
            }
            // 组件4为系统侧（充电/省电）专用，不走通知数据；本项目不复刻，直接视为空
            4 -> BEmpty
            6 -> {
                // 图文组件6：必传内容 = 数字（大字 textInfo.title）+ 图片（数字最多 3 个）
                val title = titleText ?: return BEmpty // 必传
                Logger.d("BParser", "imageText6 title 观测值: \"$title\"（拟校验：纯数字 && 长度<=3）")
                // 组件6要求静态图标：文档写 type=4，但同类组件的示例取值不一，
                // 按 picKey 是否存在判定，避免整块被 type 卡掉
                if (picKey == null) return BEmpty
                BImageText6(
                    title = title,
                    narrowFont = narrowFont,
                    showHighlightColor = showHighlightColor,
                    picKey = picKey,
                )
            }
            else -> BEmpty
        }
    }

    bigIsland?.get("textInfo")?.asJsonObjectOrNull()?.let { ti ->
        val dto = ti.decodeObjectOrNull<TextInfoDto>() ?: TextInfoDto()
        val title = dto.title.takeIf { it.isNotBlank() } ?: return BEmpty
        val frontTitle = dto.frontTitle.takeIf { it.isNotBlank() }
        val content = dto.content.takeIf { it.isNotBlank() }
        val narrowFont = dto.narrowFont ?: false
        val showHighlightColor = dto.showHighlightColor ?: false
        return BTextInfo(
            frontTitle = frontTitle,
            title = title,
            content = content,
            narrowFont = narrowFont,
            showHighlightColor = showHighlightColor,
        )
    }

    bigIsland?.get("fixedWidthDigitInfo")?.asJsonObjectOrNull()?.let { fi ->
        val dto = fi.decodeObjectOrNull<FixedWidthDigitInfoDto>() ?: FixedWidthDigitInfoDto()
        val digit = dto.digit.takeIf { it.isNotBlank() } ?: return@let
        val content = dto.content.takeIf { it.isNotBlank() }
        val showHighlightColor = dto.showHighlightColor ?: false
        return BFixedWidthDigitInfo(
            digit = digit,
            content = content,
            showHighlightColor = showHighlightColor,
        )
    }

    bigIsland?.get("sameWidthDigitInfo")?.asJsonObjectOrNull()?.let { si ->
        val dto = si.decodeObjectOrNull<SameWidthDigitInfoDto>() ?: SameWidthDigitInfoDto()
        // 先尝试解析 timerInfo（兼容旧 key "timer"）
        val timerObj = dto.timerInfo?.asJsonObjectOrNull() ?: dto.timer?.asJsonObjectOrNull()
        val timer =
            timerObj?.let { to ->
                val typeExists = "timerType" in to
                if (!typeExists) {
                    null
                } else {
                    val timerDto = decodeObject<TimerInfoDto>(to)
                    TimerInfo(
                        timerType = timerDto.timerType ?: 0,
                        timerWhen = timerDto.timerWhen ?: 0L,
                        timerTotal = timerDto.timerTotal ?: 0L,
                        timerSystemCurrent = timerDto.timerSystemCurrent ?: 0L,
                    )
                }
            }

        // 若无 timerInfo 或不合法，则回退到 digit
        val digit = dto.digit.takeIf { it.isNotBlank() }

        // 二选一：timer 或 digit 至少一个存在
        if (timer == null && digit == null) return@let

        val content = dto.content.takeIf { it.isNotBlank() }
        val showHighlightColor = dto.showHighlightColor ?: false
        return BSameWidthDigitInfo(
            digit = digit,
            timer = timer,
            content = content,
            showHighlightColor = showHighlightColor,
        )
    }

    bigIsland?.get("progressTextInfo")?.asJsonObjectOrNull()?.let { root ->
        val dto = root.decodeObjectOrNull<ProgressTextInfoDto>() ?: ProgressTextInfoDto()
        val ti = dto.textInfo?.asJsonObjectOrNull()?.decodeObjectOrNull<TextInfoDto>() ?: TextInfoDto()
        val frontTitle = ti.frontTitle.takeIf { it.isNotBlank() }
        val title = ti.title.takeIf { it.isNotBlank() }
        val content = ti.content.takeIf { it.isNotBlank() }
        val narrowFont = ti.narrowFont ?: false
        val showHighlightColor = ti.showHighlightColor ?: false

        // progressInfo (required)
        val pInfo = dto.progressInfo?.asJsonObjectOrNull() ?: return@let
        val pDto = pInfo.decodeObjectOrNull<ProgressTextLiteDto>() ?: ProgressTextLiteDto()
        val progress = pDto.progress ?: -1
        if (progress !in 0..100) return@let
        val colorReach = pDto.colorReach.takeIf { it.isNotBlank() }
        val colorUnReach = pDto.colorUnReach.takeIf { it.isNotBlank() }
        val isCCW = pDto.isCCW ?: false

        // picInfo (optional but if present must be type=1 & pic required)
        val picObj = dto.picInfo?.asJsonObjectOrNull()
        val picRaw =
            picObj?.let { po ->
                val poDto = po.decodeObjectOrNull<PicInfoLiteDto>() ?: PicInfoLiteDto()
                val typeOk = (poDto.type ?: 0) == 1
                val key = poDto.pic.takeIf { it.isNotBlank() }
                if (typeOk) key else null
            }
        val picKey: String? = resolvePicKey(picRaw, picFunction, aodPic)

        return BProgressTextInfo(
            frontTitle = frontTitle,
            title = title,
            content = content,
            narrowFont = narrowFont,
            showHighlightColor = showHighlightColor,
            progress = progress,
            colorReach = colorReach,
            colorUnReach = colorUnReach,
            isCCW = isCCW,
            picKey = picKey,
        )
    }

    bigIsland?.get("picInfo")?.asJsonObjectOrNull()?.let { pi ->
        val dto = pi.decodeObjectOrNull<PicInfoLiteDto>() ?: PicInfoLiteDto()
        val type = dto.type ?: -1
        if (type != 1 && type != 4) return@let
        val picRaw = dto.pic.takeIf { it.isNotBlank() } ?: return@let
        // 图标选择优先级：
        // 1. pic 字段（如果是 miui.focus.pic_ 前缀）
        // 2. picFunction（来自 highlightInfo.picFunction）
        // 3. aodPic
        val picKey: String? = resolvePicKey(picRaw, picFunction, aodPic, default = picRaw)
        return picKey?.let { BPicInfo(picKey = it, type = type) }
    }

    return BEmpty
}

/**
 * 解析 picKey 的辅助函数
 * 图标选择优先级：
 * 1. picRaw 字段（如果是 miui.focus.pic_ 前缀）
 * 2. picFunction（来自 highlightInfo.picFunction）
 * 3. aodPic
 * @param default 如果没有匹配的前缀，返回的默认值
 */
private fun resolvePicKey(
    picRaw: String?,
    picFunction: String?,
    aodPic: String?,
    default: String? = null,
): String? =
    when {
        // 优先取载荷自带的图片键：不要求 miui.focus.pic_ 前缀，
        // 前缀只是厂商约定，接收端应当按 pics 里是否存在该 key 决定能否绘制
        picRaw != null -> picRaw
        picFunction != null -> picFunction
        aodPic != null -> aodPic
        else -> default
    }
