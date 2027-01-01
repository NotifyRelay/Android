package com.xzyht.notifyrelay.superislandui.island.model.component

import com.xzyht.notifyrelay.superislandui.island.model.MultiProgressInfoDto
import com.xzyht.notifyrelay.superislandui.island.model.decodeObjectOrNull
import kotlinx.serialization.json.JsonObject

// 多进度信息：多段进度条组件
data class MultiProgressInfo(
    val title: String, // 进度描述文本
    val progress: Int, // 当前进度百分比
    val color: String? = null, // 进度条颜色
    val points: Int? = null, // 节点数量（2-4）
    val picForward: String? = null, // 进度指示器
    val picForwardWait: String? = null, // 目标指示器
    val picForwardBox: String? = null, // 进度条背景块
    val picMiddle: String? = null, // 激活的中间节点
    val picMiddleUnselected: String? = null, // 未激活的中间节点
    val picEnd: String? = null, // 激活的末尾节点
    val picEndUnselected: String? = null, // 未激活的末尾节点
)

// 解析多进度信息组件
fun parseMultiProgressInfo(json: JsonObject): MultiProgressInfo = json.decodeObjectOrNull<MultiProgressInfoDto>()?.toModel() ?: MultiProgressInfo(title = "", progress = 0)
