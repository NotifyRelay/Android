package com.xzyht.notifyrelay.superislandui.island.model.component

import com.xzyht.notifyrelay.superislandui.island.model.ActionInfoDto
import com.xzyht.notifyrelay.superislandui.island.model.TextButtonDto
import com.xzyht.notifyrelay.superislandui.island.model.decodeObjectListOrNull
import com.xzyht.notifyrelay.superislandui.island.model.decodeObjectOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

// 文本按钮模板：按钮组件4，纯文字按钮
data class TextButton(
    val actions: List<ActionInfo>, // 文字按钮列表（1-2个）
)

// 解析文本按钮组件（按钮组件4）
fun parseTextButton(json: JsonObject): TextButton = json.decodeObjectOrNull<TextButtonDto>()?.toModel() ?: TextButton(actions = emptyList())

// 解析操作列表（按钮组件）
fun parseActions(jsonArray: JsonArray): List<ActionInfo> = jsonArray.decodeObjectListOrNull<ActionInfoDto>()?.map { it.toModel() } ?: emptyList()

// 按钮UI构建已移除，仅保留数据解析逻辑
