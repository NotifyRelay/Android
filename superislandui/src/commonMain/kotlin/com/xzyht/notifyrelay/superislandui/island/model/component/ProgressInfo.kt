package com.xzyht.notifyrelay.superislandui.island.model.component

import com.xzyht.notifyrelay.superislandui.island.model.optBooleanOr
import com.xzyht.notifyrelay.superislandui.island.model.optIntOr
import com.xzyht.notifyrelay.superislandui.island.model.optNonEmptyString
import kotlinx.serialization.json.JsonObject

// 进度信息：定义进度条的样式和状�?
data class ProgressInfo(
    val progress: Int, // 当前进度百分�?
    val colorProgress: String? = null, // 进度条起始颜�?
    val colorProgressEnd: String? = null, // 进度条结束颜�?
    val picForward: String? = null, // 前进图形资源key
    val picMiddle: String? = null, // 中间节点选中状态资源key
    val picMiddleUnselected: String? = null, // 中间节点未选中状态资源key
    val picEnd: String? = null, // 目标点选中状态资源key
    val picEndUnselected: String? = null, // 目标点未选中状态资源key
    val isCCW: Boolean? = null, // 是否逆时针旋�?
    // 是否自更新。进度值由数据源随每次报文给出，渲染直接用 progress，
    // 本字段只说明来源方会持续推送，不改变本地绘制
    val isAutoProgress: Boolean? = null,
)

// 解析进度信息组件
fun parseProgressInfo(json: JsonObject): ProgressInfo =
    ProgressInfo(
        progress = json.optIntOr("progress", 0),
        colorProgress = json.optNonEmptyString("colorProgress"),
        colorProgressEnd = json.optNonEmptyString("colorProgressEnd"),
        picForward = json.optNonEmptyString("picForward"),
        picMiddle = json.optNonEmptyString("picMiddle"),
        picMiddleUnselected = json.optNonEmptyString("picMiddleUnselected"),
        picEnd = json.optNonEmptyString("picEnd"),
        picEndUnselected = json.optNonEmptyString("picEndUnselected"),
        isCCW = json.optBooleanOr("isCCW", false),
        isAutoProgress = json.optBooleanOr("isAutoProgress", false),
    )
