package com.xzyht.notifyrelay.superislandui.island.model.core

import com.xzyht.notifyrelay.superislandui.island.model.optIntOr
import com.xzyht.notifyrelay.superislandui.island.model.optNonBlankString
import kotlinx.serialization.json.JsonObject

/**
 * 模板背景（bgInfo）。
 *
 * 展开态卡片的底板：type=1 为整卡背景图，type=2 为右侧背景图；colorBg 在没有背景图时作底色。
 *
 * @param type 背景类型：1 全屏（默认），2 右侧
 * @param picBg 背景图在 pics 中的键
 * @param colorBg 背景色
 */
data class BgInfo(
    val type: Int = 1,
    val picBg: String? = null,
    val colorBg: String? = null,
)

/**
 * 解析 bgInfo 节点；图片键或背景色都缺失时返回 null（无背景可画）。
 */
fun parseBgInfo(json: JsonObject): BgInfo? {
    val type = json.optIntOr("type", 1)
    val picBg = json.optNonBlankString("picBg")
    val colorBg = json.optNonBlankString("colorBg")
    if (picBg == null && colorBg == null) return null
    return BgInfo(type = type, picBg = picBg, colorBg = colorBg)
}
