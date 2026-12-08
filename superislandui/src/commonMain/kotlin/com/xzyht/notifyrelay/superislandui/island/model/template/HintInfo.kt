package com.xzyht.notifyrelay.superislandui.island.model.template

import com.xzyht.notifyrelay.superislandui.island.model.component.ActionInfo
import com.xzyht.notifyrelay.superislandui.island.model.component.TimerInfo
import com.xzyht.notifyrelay.superislandui.island.model.component.parseActionInfo
import com.xzyht.notifyrelay.superislandui.island.model.component.parseTimerInfo
import com.xzyht.notifyrelay.superislandui.island.model.optIntOr
import com.xzyht.notifyrelay.superislandui.island.model.optNonEmptyString
import com.xzyht.notifyrelay.superislandui.island.model.optObjectOrNull
import kotlinx.serialization.json.JsonObject

// 提示信息模板：按钮组件2和3，包含文本和按钮
data class HintInfo(
    val type: Int, // 组件类型：1按钮组件3，2按钮组件2
    val title: String? = null, // 主要文本：关键信息
    val timerInfo: TimerInfo? = null, // 时间信息
    val subTitle: String? = null, // 主要小文本2
    val content: String? = null, // 前置文本1或图文特殊标签文本
    val subContent: String? = null, // 前置文本2
    val picContent: String? = null, // 图文特殊标签图标资源key
    val colorTitle: String? = null, // 主要文本颜色
    val colorTitleDark: String? = null, // 深色模式主要文本颜色
    val colorSubTitle: String? = null, // 主要小文本2颜色
    val colorSubTitleDark: String? = null, // 深色模式主要小文本2颜色
    val colorContent: String? = null, // 前置文本1颜色
    val colorContentDark: String? = null, // 深色模式前置文本1颜色
    val colorSubContent: String? = null, // 前置文本2颜色
    val colorSubContentDark: String? = null, // 深色模式前置文本2颜色
    val colorContentBg: String? = null, // 图文特殊标签背景色
    val actionInfo: ActionInfo? = null, // 按钮操作信息
)

// 解析提示信息组件（按钮组件2和3）
fun parseHintInfo(json: JsonObject): HintInfo =
    HintInfo(
        type = json.optIntOr("type", 1),
        title = json.optNonEmptyString("title"),
        timerInfo = json.optObjectOrNull("timerInfo")?.let { parseTimerInfo(it) },
        subTitle = json.optNonEmptyString("subTitle"),
        content = json.optNonEmptyString("content"),
        subContent = json.optNonEmptyString("subContent"),
        picContent = json.optNonEmptyString("picContent"),
        colorTitle = json.optNonEmptyString("colorTitle"),
        colorTitleDark = json.optNonEmptyString("colorTitleDark"),
        colorSubTitle = json.optNonEmptyString("colorSubTitle"),
        colorSubTitleDark = json.optNonEmptyString("colorSubTitleDark"),
        colorContent = json.optNonEmptyString("colorContent"),
        colorContentDark = json.optNonEmptyString("colorContentDark"),
        colorSubContent = json.optNonEmptyString("colorSubContent"),
        colorSubContentDark = json.optNonEmptyString("colorSubContentDark"),
        colorContentBg = json.optNonEmptyString("colorContentBg"),
        actionInfo = json.optObjectOrNull("actionInfo")?.let { parseActionInfo(it) },
    )
