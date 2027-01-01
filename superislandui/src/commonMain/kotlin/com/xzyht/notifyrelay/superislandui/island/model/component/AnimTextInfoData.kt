package com.xzyht.notifyrelay.superislandui.island.model.component

import com.xzyht.notifyrelay.superislandui.island.model.AnimTextInfoDto
import com.xzyht.notifyrelay.superislandui.island.model.decodeObjectOrNull
import kotlinx.serialization.json.JsonObject

// 动画文本组件：animTextInfo（独立于 HighlightInfo）
data class AnimIconInfo(
    val type: Int = 0, // 图片类型：0 静态图片（默认）
    val src: String,
    val srcDark: String? = null,
)

data class AnimTextInfo(
    val icon: AnimIconInfo,
    val title: String? = null, // 主要文本（与 timerInfo 至少二选一）
    val content: String? = null, // 次要文本
    val timerInfo: TimerInfo? = null, // 计时信息
    val colorTitle: String? = null,
    val colorTitleDark: String? = null,
    val colorContent: String? = null,
    val colorContentDark: String? = null,
)

fun parseAnimTextInfo(json: JsonObject): AnimTextInfo? = json.decodeObjectOrNull<AnimTextInfoDto>()?.toModel(json)
