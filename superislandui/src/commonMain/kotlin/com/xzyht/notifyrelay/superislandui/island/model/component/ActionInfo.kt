package com.xzyht.notifyrelay.superislandui.island.model.component

import com.xzyht.notifyrelay.superislandui.island.model.optBooleanOr
import com.xzyht.notifyrelay.superislandui.island.model.optIntOrNull
import com.xzyht.notifyrelay.superislandui.island.model.optNonEmptyString
import com.xzyht.notifyrelay.superislandui.island.model.optObjectOrNull
import kotlinx.serialization.json.JsonObject

// 操作信息：定义按钮或操作的行为和样式
data class ActionInfo(
    val action: String? = null, // 系统预定义action的key
    val actionIcon: String? = null, // 按钮图标资源key
    val actionIconDark: String? = null, // 深色模式按钮图标
    val actionTitle: String? = null, // 按钮文本
    val actionTitleColor: String? = null, // 按钮文本颜色
    val actionTitleColorDark: String? = null, // 深色模式按钮文本颜色
    val actionBgColor: String? = null, // 按钮背景颜色
    val actionBgColorDark: String? = null, // 深色模式按钮背景颜色
    val actionBgPressColor: String? = null, // 按下时的背景色
    val actionBgPressColorDark: String? = null, // 深色模式按下背景色
    val actionIntentType: Int? = null, // 跳转类型：1 activity, 2 broadcast, 3 service
    val actionIntent: String? = null, // 跳转URI
    val clickWithCollapse: Boolean? = null, // 点击是否收起面板
    val type: Int? = null, // 按钮类型：0普通，1进度条文字
    val progressInfo: ProgressInfo? = null, // 进度按钮的进度信息
)

// 解析操作信息组件（按钮等）
fun parseActionInfo(json: JsonObject): ActionInfo =
    ActionInfo(
        action = json.optNonEmptyString("action"),
        actionIcon = json.optNonEmptyString("actionIcon"),
        actionIconDark = json.optNonEmptyString("actionIconDark"),
        actionTitle = json.optNonEmptyString("actionTitle"),
        actionTitleColor = json.optNonEmptyString("actionTitleColor"),
        actionTitleColorDark = json.optNonEmptyString("actionTitleColorDark"),
        actionBgColor = json.optNonEmptyString("actionBgColor"),
        actionBgColorDark = json.optNonEmptyString("actionBgColorDark"),
        actionBgPressColor = json.optNonEmptyString("actionBgPressColor"),
        actionBgPressColorDark = json.optNonEmptyString("actionBgPressColorDark"),
        actionIntentType = json.optIntOrNull("actionIntentType"),
        actionIntent = json.optNonEmptyString("actionIntent"),
        clickWithCollapse = json.optBooleanOr("clickWithCollapse", false),
        type = json.optIntOrNull("type"),
        progressInfo = json.optObjectOrNull("progressInfo")?.let { parseProgressInfo(it) },
    )

// 按钮UI构建已移除，仅保留数据解析逻辑
