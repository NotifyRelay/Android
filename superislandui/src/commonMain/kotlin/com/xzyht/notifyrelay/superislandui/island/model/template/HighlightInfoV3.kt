package com.xzyht.notifyrelay.superislandui.island.model.template

import com.xzyht.notifyrelay.superislandui.island.model.component.ActionInfo
import com.xzyht.notifyrelay.superislandui.island.model.component.parseActionInfo
import com.xzyht.notifyrelay.superislandui.island.model.optBooleanOr
import com.xzyht.notifyrelay.superislandui.island.model.optNonEmptyString
import com.xzyht.notifyrelay.superislandui.island.model.optObjectOrNull
import kotlinx.serialization.json.JsonObject

// 按钮组件5：highlightInfoV3（OS3 新增模板 17 / 18 / 19）
// 高亮文本（primaryText）+ 补充文本（secondaryText）+ 文字标签（highLightText）+ 圆头图文按钮（actionInfo）
data class HighlightInfoV3(
    val primaryText: String? = null, // 高亮文本
    val secondaryText: String? = null, // 补充文本
    val showSecondaryLine: Boolean = false, // 补充文本是否划线
    val highLightText: String? = null, // 文字标签
    val primaryColor: String? = null,
    val secondaryColor: String? = null,
    val highLightTextColor: String? = null,
    val highLightbgColor: String? = null,
    val primaryColorDark: String? = null,
    val secondaryColorDark: String? = null,
    val highLightTextColorDark: String? = null,
    val highLightbgColorDark: String? = null,
    val actionInfo: ActionInfo? = null, // 圆头图文按钮
)

// 解析按钮组件5（highlightInfoV3）
fun parseHighlightInfoV3(json: JsonObject): HighlightInfoV3 =
    HighlightInfoV3(
        primaryText = json.optNonEmptyString("primaryText"),
        secondaryText = json.optNonEmptyString("secondaryText"),
        showSecondaryLine = json.optBooleanOr("showSecondaryLine", false),
        highLightText = json.optNonEmptyString("highLightText"),
        primaryColor = json.optNonEmptyString("primaryColor"),
        secondaryColor = json.optNonEmptyString("secondaryColor"),
        highLightTextColor = json.optNonEmptyString("highLightTextColor"),
        highLightbgColor = json.optNonEmptyString("highLightbgColor"),
        primaryColorDark = json.optNonEmptyString("primaryColorDark"),
        secondaryColorDark = json.optNonEmptyString("secondaryColorDark"),
        highLightTextColorDark = json.optNonEmptyString("highLightTextColorDark"),
        highLightbgColorDark = json.optNonEmptyString("highLightbgColorDark"),
        actionInfo = json.optObjectOrNull("actionInfo")?.let { parseActionInfo(it) },
    )
