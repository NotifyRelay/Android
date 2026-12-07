package com.xzyht.notifyrelay.superislandui.island.model.core

import com.xzyht.notifyrelay.base.log.Logger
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
import com.xzyht.notifyrelay.superislandui.island.model.optArrayOrNull
import com.xzyht.notifyrelay.superislandui.island.model.optBooleanOr
import com.xzyht.notifyrelay.superislandui.island.model.optIntOr
import com.xzyht.notifyrelay.superislandui.island.model.optLongOr
import com.xzyht.notifyrelay.superislandui.island.model.optNonEmptyString
import com.xzyht.notifyrelay.superislandui.island.model.optObjectOrNull
import com.xzyht.notifyrelay.superislandui.island.model.optStringOr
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
        // Logger.d("超级岛", "开始解析param_v2: ${jsonString.take(200)}...")
        val element = Json.parseToJsonElement(jsonString)
        if (element is JsonNull) return null
        val json = element.jsonObject
        val business = json.optStringOr("business", "").takeIf { it.isNotBlank() }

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
        val extraInfo = json.optObjectOrNull("extraInfo")

        // 解析各个字段，每个字段单独try-catch，避免一个字段解析失败导致整体失败
        try {
            anim = json.optObjectOrNull("animTextInfo")?.let { parseAnimTextInfo(it) }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析animTextInfo失败: ${e.message}")
        }

        try {
            highlight = json.optObjectOrNull("highlightInfo")?.let { parseHighlightInfo(it) }
                ?: parseHighlightFromIconText(json)
        } catch (e: Exception) {
            Logger.w("超级岛", "解析highlightInfo失败: ${e.message}")
        }

        try {
            baseInfo = json.optObjectOrNull("baseInfo")?.let { parseBaseInfo(it) }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析baseInfo失败: ${e.message}")
        }

        try {
            chatInfo = json.optObjectOrNull("chatInfo")?.let { parseChatInfo(it) }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析chatInfo失败: ${e.message}")
        }

        try {
            picInfo = json.optObjectOrNull("picInfo")?.let { parsePicInfo(it) }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析picInfo失败: ${e.message}")
        }

        try {
            progressInfo = json.optObjectOrNull("progressInfo")?.let { parseProgressInfo(it) }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析progressInfo失败: ${e.message}")
        }

        try {
            multiProgressInfo =
                json.optObjectOrNull("multiProgressInfo")?.let {
                    parseMultiProgressInfo(
                        it,
                    )
                }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析multiProgressInfo失败: ${e.message}")
        }

        try {
            actions = json.optArrayOrNull("actions")?.let { parseActions(it) }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析actions失败: ${e.message}")
        }

        try {
            hintInfo = json.optObjectOrNull("hintInfo")?.let { parseHintInfo(it) }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析hintInfo失败: ${e.message}")
        }

        try {
            // 模板里 textButton 直接是 actionInfo 数组，也兼容包一层 {"actions": [...]} 的写法
            textButton =
                json.optArrayOrNull("textButton")?.let { TextButton(parseActions(it)) }
                    ?: json.optObjectOrNull("textButton")?.let { parseTextButton(it) }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析textButton失败: ${e.message}")
        }

        try {
            iconTextInfo = json.optObjectOrNull("iconTextInfo")?.let { parseIconTextInfo(it) }
                ?: json.optObjectOrNull("coverInfo")?.let { cover ->
                    IconTextInfo(
                        animIconInfo =
                            IconTextAnimIcon(src = cover.optNonEmptyString("picCover")),
                        title = cover.optNonEmptyString("title"),
                        content = cover.optNonEmptyString("content"),
                        subContent = cover.optNonEmptyString("subContent"),
                        colors = parseTextColors(cover),
                    )
                }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析iconTextInfo失败: ${e.message}")
        }

        try {
            highlightInfoV3 = json.optObjectOrNull("highlightInfoV3")?.let { parseHighlightInfoV3(it) }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析highlightInfoV3失败: ${e.message}")
        }

        // 提取 aodPic 和 picFunction 用于解析 A/B 区组件
        val aodPic = json.optStringOr("aodPic", "").takeIf { it.isNotBlank() }
        val picFunction =
            highlight?.picFunction ?: json
                .optObjectOrNull("highlightInfo")
                ?.optStringOr("picFunction", "")
                ?.takeIf { it.isNotBlank() }

        try {
            paramIsland =
                (
                    json.optObjectOrNull("param_island")
                        ?: json.optObjectOrNull("paramIsland")
                        ?: json.optObjectOrNull("islandParam")
                )?.let { parseParamIsland(it, picFunction, aodPic) }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析paramIsland失败: ${e.message}")
        }

        try {
            bgInfo = json.optObjectOrNull("bgInfo")?.let { parseBgInfo(it) }
        } catch (e: Exception) {
            Logger.w("超级岛", "解析bgInfo失败: ${e.message}")
        }

        // 进度组件1（progressInfo 带前进图形/中间节点/目标点）与进度组件3（multiProgressInfo）是两个模板：
        // 前者是单条进度条上的图形，后者是分段进度条上的圆点，不能互相推导。
        val finalMultiProgressInfo = multiProgressInfo

        val paramV2 =
            ParamV2(
                business = business,
                protocol = json.optIntOr("protocol", -1).takeIf { it != -1 },
                islandFirstFloat = json.optBooleanOr("islandFirstFloat", true),
                enableFloat = json.optBooleanOr("enableFloat", false),
                updatable = json.optBooleanOr("updatable", false),
                timeout = json.optIntOr("timeout", -1).takeIf { it != -1 },
                aodTitle = json.optStringOr("aodTitle", "").takeIf { it.isNotBlank() },
                ticker = json.optStringOr("ticker", "").takeIf { it.isNotBlank() },
                tickerPic = json.optStringOr("tickerPic", "").takeIf { it.isNotBlank() },
                orderId = json.optStringOr("orderId", "").takeIf { it.isNotBlank() },
                sequence = json.optLongOr("sequence", -1L).takeIf { it >= 0L },
                reopen = json.optStringOr("reopen", "").takeIf { it.isNotBlank() },
                cancel = json.optBooleanOr("cancel", false),
                // 车辆信息既可放在 param_v2 顶层，也可放在 extraInfo 里
                carType = extraInfo?.optStringOr("carType", "")?.takeIf { it.isNotBlank() },
                carColor = extraInfo?.optStringOr("carColor", "")?.takeIf { it.isNotBlank() },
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

        // Logger.d("超级岛", "解析param_v2成功: business=$business, baseInfo=${paramV2.baseInfo != null}")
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
    val iconText = root.optObjectOrNull("iconTextInfo") ?: return null
    val title = iconText.optStringOr("title", "").takeIf { it.isNotBlank() }
    val content = iconText.optStringOr("content", "").takeIf { it.isNotBlank() }
    val sub =
        sequenceOf("subTitle", "tip", "desc", "description")
            .map { key -> iconText.optStringOr(key, "") }
            .firstOrNull { it.isNotBlank() }
    if (title == null && content == null && sub == null) return null

    val animIcon = iconText.optObjectOrNull("animIconInfo")
    val iconKey = animIcon?.optStringOr("src", "")?.takeIf { it.isNotBlank() }
    val iconKeyDark = animIcon?.optStringOr("srcDark", "")?.takeIf { it.isNotBlank() }

    val paramIsland = (
        root.optObjectOrNull("param_island")
            ?: root.optObjectOrNull("paramIsland")
            ?: root.optObjectOrNull("islandParam")
    )
    val big =
        parseBigIslandArea(
            paramIsland?.optObjectOrNull("bigIslandArea") ?: paramIsland?.optObjectOrNull(
                "bigIsland",
            ),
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
                title = iconText.optStringOr("titleColor", "").takeIf { it.isNotBlank() },
                content = iconText.optStringOr("contentColor", "").takeIf { it.isNotBlank() },
                subContent = iconText.optStringOr("subtitleColor", "").takeIf { it.isNotBlank() },
            ),
        bigImageLeft = leftPic,
        bigImageRight = rightPic,
        iconOnly = true,
    )
}
