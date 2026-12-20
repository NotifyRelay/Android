package com.xzyht.notifyrelay.superislandui.island.model.component

import com.xzyht.notifyrelay.superislandui.island.model.optIntOr
import com.xzyht.notifyrelay.superislandui.island.model.optIntOrNull
import com.xzyht.notifyrelay.superislandui.island.model.optNonEmptyString
import com.xzyht.notifyrelay.superislandui.island.model.optStringOr
import kotlinx.serialization.json.JsonObject

// 多进度信息：多段进度条组�?
data class MultiProgressInfo(
    val title: String, // 进度描述文本
    val progress: Int, // 当前进度百分�?
    val color: String? = null, // 进度条颜�?
    val points: Int? = null, // 节点数量�?-4�?
    val picForward: String? = null, // 进度指示�?
    val picForwardWait: String? = null, // 目标指示�?
    val picForwardBox: String? = null, // 进度条背景块
    val picMiddle: String? = null, // 激活的中间节点
    val picMiddleUnselected: String? = null, // 未激活的中间节点
    val picEnd: String? = null, // 激活的末尾节点
    val picEndUnselected: String? = null, // 未激活的末尾节点
)

// 解析多进度信息组�?
fun parseMultiProgressInfo(json: JsonObject): MultiProgressInfo {
    val middleUnselected =
        sequenceOf(
            json.optStringOr("picMiddleUnselected", ""),
            json.optStringOr("picMiddelUnselected", ""),
        ).firstOrNull { it.isNotEmpty() }
    return MultiProgressInfo(
        title = json.optStringOr("title", ""),
        progress = json.optIntOr("progress", 0),
        color = json.optNonEmptyString("color"),
        points = json.optIntOrNull("points"),
        picForward = json.optNonEmptyString("picForward"),
        picForwardWait = json.optNonEmptyString("picForwardWait"),
        picForwardBox = json.optNonEmptyString("picForwardBox"),
        picMiddle = json.optNonEmptyString("picMiddle"),
        picMiddleUnselected = middleUnselected,
        picEnd = json.optNonEmptyString("picEnd"),
        picEndUnselected = json.optNonEmptyString("picEndUnselected"),
    )
}
