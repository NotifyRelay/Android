package com.xzyht.notifyrelay.superislandui.island.model.core

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.superislandui.island.model.ActionInfoDto
import com.xzyht.notifyrelay.superislandui.island.model.CoverInfoDto
import com.xzyht.notifyrelay.superislandui.island.model.ExtraInfoDto
import com.xzyht.notifyrelay.superislandui.island.model.ParamV2Dto
import com.xzyht.notifyrelay.superislandui.island.model.asJsonObjectOrNull
import com.xzyht.notifyrelay.superislandui.island.model.component.ActionInfo
import com.xzyht.notifyrelay.superislandui.island.model.component.AnimTextInfo
import com.xzyht.notifyrelay.superislandui.island.model.component.MultiProgressInfo
import com.xzyht.notifyrelay.superislandui.island.model.component.ProgressInfo
import com.xzyht.notifyrelay.superislandui.island.model.component.TextButton
import com.xzyht.notifyrelay.superislandui.island.model.component.parseActions
import com.xzyht.notifyrelay.superislandui.island.model.component.parseAnimTextInfo
import com.xzyht.notifyrelay.superislandui.island.model.component.parseMultiProgressInfo
import com.xzyht.notifyrelay.superislandui.island.model.component.parseProgressInfo
import com.xzyht.notifyrelay.superislandui.island.model.component.parseTextButton
import com.xzyht.notifyrelay.superislandui.island.model.decodeObjectListOrNull
import com.xzyht.notifyrelay.superislandui.island.model.decodeObjectOrNull
import com.xzyht.notifyrelay.superislandui.island.model.template.BaseInfo
import com.xzyht.notifyrelay.superislandui.island.model.template.ChatInfo
import com.xzyht.notifyrelay.superislandui.island.model.template.HighlightInfo
import com.xzyht.notifyrelay.superislandui.island.model.template.HighlightInfoV3
import com.xzyht.notifyrelay.superislandui.island.model.template.HintInfo
import com.xzyht.notifyrelay.superislandui.island.model.template.IconTextAnimIcon
import com.xzyht.notifyrelay.superislandui.island.model.template.IconTextInfo
import com.xzyht.notifyrelay.superislandui.island.model.template.PicInfo
import com.xzyht.notifyrelay.superislandui.island.model.template.TextColors
import com.xzyht.notifyrelay.superislandui.island.model.template.parseBaseInfo
import com.xzyht.notifyrelay.superislandui.island.model.template.parseChatInfo
import com.xzyht.notifyrelay.superislandui.island.model.template.parseHighlightInfo
import com.xzyht.notifyrelay.superislandui.island.model.template.parseHighlightInfoV3
import com.xzyht.notifyrelay.superislandui.island.model.template.parseHintInfo
import com.xzyht.notifyrelay.superislandui.island.model.template.parseIconTextInfo
import com.xzyht.notifyrelay.superislandui.island.model.template.parsePicInfo
import com.xzyht.notifyrelay.superislandui.island.model.template.parseTextColors
import com.xzyht.notifyrelay.superislandui.island.parse.parseBigIslandArea
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

// 摘要态组件解析

// 参数 V2 总容器，使用分支选择不同模板
data class ParamV2(
    val baseInfo: BaseInfo? = null, // 文本组件
    val chatInfo: ChatInfo? = null, // IM图文组件
    val highlightInfo: HighlightInfo? = null, // 强调图文组件
    val animTextInfo: AnimTextInfo? = null, // 动画文本组件
    val picInfo: PicInfo? = null, // 识别图形组件
    val progressInfo: ProgressInfo? = null, // 进度组件
    val multiProgressInfo: MultiProgressInfo? = null, // 多进度组件
    val actions: List<ActionInfo>? = null, // 按钮组件
    val hintInfo: HintInfo? = null, // 提示组件（按钮组件2/3）
    val textButton: TextButton? = null, // 文本按钮组件
    val iconTextInfo: IconTextInfo? = null, // 新图文组件（OS3 模板 14/14-2/16/17/18/22）
    val highlightInfoV3: HighlightInfoV3? = null, // 按钮组件5（OS3 模板 17/18/19）
    val paramIsland: ParamIsland? = null, // 摘要态组件
    val bgInfo: BgInfo? = null, // 展开态模板背景
    val business: String? = null, // 可选的业务标识（例如 miui_flashlight）
    val aodPic: String? = null, // AOD图片键
    val picFunction: String? = null, // 功能图标键
    // 通知级属性：决定首次是否展开、何时自动消失，以及息屏与状态栏文案
    val protocol: Int? = null, // 协议版本
    val islandFirstFloat: Boolean? = null, // 首次出现是否直接展开，默认 true
    val enableFloat: Boolean? = null, // 更新时是否自动展开，默认 false
    val updatable: Boolean? = null, // 是否为持续性通知
    val timeout: Int? = null, // 通知消失时间，单位分钟
    val aodTitle: String? = null, // 息屏显示文案
    val ticker: String? = null, // 状态栏焦点文案
    val tickerPic: String? = null, // 状态栏焦点图标
    val orderId: String? = null, // 订单号：同一业务多次更新的归组键
    val sequence: Long? = null, // 本订单第几次更新，用于丢弃乱序报文
    val reopen: String? = null, // 同 id 通知被取消后再次发送是否显示
    val cancel: Boolean? = null, // 直接结束通知
    val carType: String? = null, // 车辆类型（extraInfo）
    val carColor: String? = null, // 车辆颜色（extraInfo）
)

// 解析param_v2总容器，根据不同字段选择对应的子组件解析
fun parseParamV2(jsonString: String): ParamV2? =
    try {
        val element = Json.parseToJsonElement(jsonString)
        if (element is JsonNull) return null
        val json = element.jsonObject
        val dto = json.decodeObjectOrNull<ParamV2Dto>() ?: ParamV2Dto()
        val business = dto.business.takeIf { it.isNotBlank() }

        // 逐个字段解析，确保每个字段解析失败不会影响整体解析
        var anim: AnimTextInfo? = null
        var highlight: HighlightInfo? = null
        var baseInfo: BaseInfo? = null
        var chatInfo: ChatInfo? = null
        var picInfo: PicInfo? = null
        var progressInfo: ProgressInfo? = null
        var multiProgressInfo: MultiProgressInfo? = null
        var actions: List<ActionInfo>? = null
        var hintInfo: HintInfo? = null
        var textButton: TextButton? = null
        var iconTextInfo: IconTextInfo? = null
        var highlightInfoV3: HighlightInfoV3? = null
        var paramIsland: ParamIsland? = null
        var bgInfo: BgInfo? = null
        val extraInfo = dto.extraInfo?.asJsonObjectOrNull()

        // 解析各个字段，每个字段单独try-catch，避免一个字段解析失败导致整体失败
        try {
            anim = dto.animTextInfo?.asJsonObjectOrNull()?.let { parseAnimTextInfo(it) }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析animTextInfo失败: ${e.message}")
        }

        try {
            highlight = dto.highlightInfo?.asJsonObjectOrNull()?.let { parseHighlightInfo(it) }
                ?: parseHighlightFromIconText(json)
        } catch (e: Exception) {
            Logger.w("超级岛", "解析highlightInfo失败: ${e.message}")
        }

        try {
            baseInfo = dto.baseInfo?.asJsonObjectOrNull()?.let { parseBaseInfo(it) }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析baseInfo失败: ${e.message}")
        }

        try {
            chatInfo = dto.chatInfo?.asJsonObjectOrNull()?.let { parseChatInfo(it) }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析chatInfo失败: ${e.message}")
        }

        try {
            picInfo = dto.picInfo?.asJsonObjectOrNull()?.let { parsePicInfo(it) }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析picInfo失败: ${e.message}")
        }

        try {
            progressInfo = dto.progressInfo?.asJsonObjectOrNull()?.let { parseProgressInfo(it) }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析progressInfo失败: ${e.message}")
        }

        try {
            multiProgressInfo = dto.multiProgressInfo?.asJsonObjectOrNull()?.let { parseMultiProgressInfo(it) }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析multiProgressInfo失败: ${e.message}")
        }

        try {
            actions = dto.actions?.let { parseActions(it as? kotlinx.serialization.json.JsonArray ?: return@let null) }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析actions失败: ${e.message}")
        }

        try {
            hintInfo = dto.hintInfo?.asJsonObjectOrNull()?.let { parseHintInfo(it) }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析hintInfo失败: ${e.message}")
        }

        try {
            // 模板里 textButton 直接是 actionInfo 数组，也兼容包一层 {"actions": [...]} 的写法
            textButton =
                dto.textButton?.decodeObjectListOrNull<ActionInfoDto>()?.let { list ->
                    TextButton(list.map { it.toModel() })
                } ?: dto.textButton?.asJsonObjectOrNull()?.let { parseTextButton(it) }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析textButton失败: ${e.message}")
        }

        try {
            iconTextInfo = dto.iconTextInfo?.asJsonObjectOrNull()?.let { parseIconTextInfo(it) }
                ?: dto.coverInfo?.asJsonObjectOrNull()?.let { cover ->
                    val coverDto = cover.decodeObjectOrNull<CoverInfoDto>() ?: CoverInfoDto()
                    IconTextInfo(
                        animIconInfo = IconTextAnimIcon(src = coverDto.picCover.takeIf { it.isNotEmpty() }),
                        title = coverDto.title.takeIf { it.isNotEmpty() },
                        content = coverDto.content.takeIf { it.isNotEmpty() },
                        subContent = coverDto.subContent.takeIf { it.isNotEmpty() },
                        colors = parseTextColors(cover),
                    )
                }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析iconTextInfo失败: ${e.message}")
        }

        try {
            highlightInfoV3 = dto.highlightInfoV3?.asJsonObjectOrNull()?.let { parseHighlightInfoV3(it) }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析highlightInfoV3失败: ${e.message}")
        }

        // 提取 aodPic 和 picFunction 用于解析 A/B 区组件
        val aodPic = dto.aodPic.takeIf { it.isNotBlank() }
        val picFunction =
            highlight?.picFunction ?: dto.highlightInfo
                ?.asJsonObjectOrNull()
                ?.decodeObjectOrNull<com.xzyht.notifyrelay.superislandui.island.model.HighlightInfoDto>()
                ?.picFunction
                ?.takeIf { it.isNotBlank() }

        try {
            paramIsland =
                (
                    dto.param_island?.asJsonObjectOrNull()
                        ?: dto.paramIsland?.asJsonObjectOrNull()
                        ?: dto.islandParam?.asJsonObjectOrNull()
                )?.let { parseParamIsland(it, picFunction, aodPic) }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析paramIsland失败: ${e.message}")
        }

        try {
            bgInfo = dto.bgInfo?.asJsonObjectOrNull()?.let { parseBgInfo(it) }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析bgInfo失败: ${e.message}")
        }

        // 进度组件1（progressInfo 带前进图形/中间节点/目标点）与进度组件3（multiProgressInfo）是两个模板：
        // 前者是单条进度条上的图形，后者是分段进度条上的圆点，不能互相推导。
        val finalMultiProgressInfo = multiProgressInfo
        val extraDto = extraInfo?.decodeObjectOrNull<ExtraInfoDto>() ?: ExtraInfoDto()
        val carType = extraDto.carType.takeIf { it.isNotBlank() }
        val carColor = extraDto.carColor.takeIf { it.isNotBlank() }

        val paramV2 =
            ParamV2(
                business = business,
                protocol = dto.protocol?.takeIf { it != -1 },
                islandFirstFloat = dto.islandFirstFloat ?: true,
                enableFloat = dto.enableFloat ?: false,
                updatable = dto.updatable ?: false,
                timeout = dto.timeout?.takeIf { it != -1 },
                aodTitle = dto.aodTitle.takeIf { it.isNotBlank() },
                ticker = dto.ticker.takeIf { it.isNotBlank() },
                tickerPic = dto.tickerPic.takeIf { it.isNotBlank() },
                orderId = dto.orderId.takeIf { it.isNotBlank() },
                sequence = dto.sequence?.takeIf { it >= 0L },
                reopen = dto.reopen.takeIf { it.isNotBlank() },
                cancel = dto.cancel ?: false,
                // 车辆信息既可放在 param_v2 顶层，也可放在 extraInfo 里
                carType = carType,
                carColor = carColor,
                baseInfo = baseInfo,
                chatInfo = chatInfo,
                highlightInfo = highlight,
                animTextInfo = anim,
                picInfo = picInfo,
                progressInfo = progressInfo,
                multiProgressInfo = finalMultiProgressInfo,
                actions = actions,
                hintInfo = hintInfo,
                textButton = textButton,
                iconTextInfo = iconTextInfo,
                highlightInfoV3 = highlightInfoV3,
                paramIsland = paramIsland,
                bgInfo = bgInfo,
                aodPic = aodPic,
                picFunction = highlight?.picFunction ?: picFunction,
            )

        Logger.d("超级岛", "ParamV2解析结果: paramIsland=${paramIsland != null}, highlight=${highlight != null}, baseInfo=${baseInfo != null}, actions=${actions?.size}")
        if (paramIsland != null) {
            Logger.d("超级岛", "paramIsland详情: verCode=${paramIsland.bigIslandArea?.verificationCode}, isVerCode=${paramIsland.bigIslandArea?.isVerificationCode}")
        }

        paramV2
    } catch (e: Exception) {
        run {
            Logger.w("超级岛", "解析param_v2失败: ${e.message}")
            Logger.w("超级岛", "失败的JSON: ${jsonString.take(300)}...")
            Logger.w("超级岛", "解析param_v2异常", e)
        }
        null
    }

private fun parseHighlightFromIconText(root: JsonObject): HighlightInfo? {
    val iconText = root["iconTextInfo"]?.asJsonObjectOrNull() ?: return null
    val dto = iconText.decodeObjectOrNull<com.xzyht.notifyrelay.superislandui.island.model.IconTextInfoDto>() ?: return null
    val title = dto.title.takeIf { it.isNotBlank() }
    val content = dto.content.takeIf { it.isNotBlank() }
    val sub =
        sequenceOf(dto.subTitle, dto.tip, dto.desc, dto.description)
            .map { it }
            .firstOrNull { it.isNotBlank() }
    if (title == null && content == null && sub == null) return null

    val animIcon = iconText["animIconInfo"]?.asJsonObjectOrNull()
    val iconKey = animIcon?.get("src")?.let { (it as? kotlinx.serialization.json.JsonPrimitive)?.content }?.takeIf { it.isNotBlank() }
    val iconKeyDark = animIcon?.get("srcDark")?.let { (it as? kotlinx.serialization.json.JsonPrimitive)?.content }?.takeIf { it.isNotBlank() }

    val paramIsland =
        root["param_island"]?.asJsonObjectOrNull()
            ?: root["paramIsland"]?.asJsonObjectOrNull()
            ?: root["islandParam"]?.asJsonObjectOrNull()
    val big =
        parseBigIslandArea(
            paramIsland?.get("bigIslandArea")?.asJsonObjectOrNull() ?: paramIsland?.get("bigIsland")?.asJsonObjectOrNull(),
            picFunction = iconKey,
        )
    val leftPic = big?.leftImage
    val rightPic = big?.rightImage

    return HighlightInfo(
        title = title,
        content = content,
        subContent = sub,
        picFunction = iconKey,
        picFunctionDark = iconKeyDark,
        colors =
            TextColors(
                title = dto.titleColor.takeIf { it.isNotBlank() },
                content = dto.contentColor.takeIf { it.isNotBlank() },
                subContent = dto.subtitleColor.takeIf { it.isNotBlank() },
            ),
        bigImageLeft = leftPic,
        bigImageRight = rightPic,
        iconOnly = true,
    )
}
