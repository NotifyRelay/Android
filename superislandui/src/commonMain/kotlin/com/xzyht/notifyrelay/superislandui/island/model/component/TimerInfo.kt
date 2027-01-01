package com.xzyht.notifyrelay.superislandui.island.model.component

import com.xzyht.notifyrelay.superislandui.island.model.TimerInfoDto
import com.xzyht.notifyrelay.superislandui.island.model.decodeObject
import kotlinx.serialization.json.JsonObject

// 定时器信息：用于计时功能，支持倒计时、正计时。
data class TimerInfo(
    val timerType: Int, // 计时类型：-2倒计时暂停，-1倒计时开始，0默认，1正计时开始，2正计时暂停
    val timerWhen: Long, // 计时起点时间戳（毫秒）
    val timerTotal: Long, // 计时总进度
    val timerSystemCurrent: Long, // 计时系统当前时间戳（毫秒）
)

// 解析定时器信息组件（DTO 反序列化，字段语义与历史 optXxx 一致）
fun parseTimerInfo(json: JsonObject): TimerInfo = decodeObject<TimerInfoDto>(json).toModel()
