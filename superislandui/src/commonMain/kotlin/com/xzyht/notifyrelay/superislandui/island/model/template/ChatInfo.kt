package com.xzyht.notifyrelay.superislandui.island.model.template

import com.xzyht.notifyrelay.superislandui.island.model.ChatInfoDto
import com.xzyht.notifyrelay.superislandui.island.model.component.TimerInfo
import com.xzyht.notifyrelay.superislandui.island.model.decodeObjectOrNull
import kotlinx.serialization.json.JsonObject

// 聊天信息模板：IM图文组件，显示头像、主要文本、次要文本
data class ChatInfo(
    val picProfile: String? = null, // 头像图片资源key
    val picProfileDark: String? = null, // 深色模式头像图片
    val appIconPkg: String? = null, // 自定义应用图标包名
    val title: String? = null, // 主要文本：关键信息
    val content: String? = null, // 次要文本：补充描述
    val timerInfo: TimerInfo? = null, // 时间信息
    val colorTitle: String? = null, // 主要文本颜色
    val colorTitleDark: String? = null, // 深色模式主要文本颜色
    val colorContent: String? = null, // 次要文本颜色
    val colorContentDark: String? = null, // 深色模式次要文本颜色
)

// 解析聊天信息组件（IM图文组件）
fun parseChatInfo(json: JsonObject): ChatInfo = json.decodeObjectOrNull<ChatInfoDto>()?.toModel(json) ?: ChatInfo()
