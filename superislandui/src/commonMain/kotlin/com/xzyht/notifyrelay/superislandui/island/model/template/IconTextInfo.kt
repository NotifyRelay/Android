package com.xzyht.notifyrelay.superislandui.island.model.template

import com.xzyht.notifyrelay.superislandui.island.model.optIntOr
import com.xzyht.notifyrelay.superislandui.island.model.optNonEmptyString
import com.xzyht.notifyrelay.superislandui.island.model.optObjectOrNull
import com.xzyht.notifyrelay.superislandui.island.model.optStringOr
import kotlinx.serialization.json.JsonObject

// 新图文组件：iconTextInfo（OS3 新增模板 14 / 14-2 / 16 / 17 / 18 / 22）
// 图片（animIconInfo）+ 主要文本（title）+ 次要文本1（content）+ 次要文本2（subContent）
data class IconTextInfo(
    val animIconInfo: IconTextAnimIcon? = null, // 图片
    val title: String? = null, // 主要文本
    val content: String? = null, // 次要文本1
    val subContent: String? = null, // 次要文本2
    val colors: TextColors = TextColors(), // 三段文本的深浅两套配色
)

// 新图文组件内的图片资源（animIconInfo）
data class IconTextAnimIcon(
    val type: Int = 0, // 图片类型：0 静态图片（默认）
    val src: String? = null, // pics Bundle 中 key
    val srcDark: String? = null, // 深色模式静态图
)

// 解析新图文组件（iconTextInfo）
fun parseIconTextInfo(json: JsonObject): IconTextInfo =
    IconTextInfo(
        animIconInfo =
            json.optObjectOrNull("animIconInfo")?.let { obj ->
                IconTextAnimIcon(
                    type = obj.optIntOr("type", 0),
                    src = obj.optStringOr("src", "").takeIf { it.isNotEmpty() },
                    srcDark = obj.optStringOr("srcDark", "").takeIf { it.isNotEmpty() },
                )
            },
        title = json.optNonEmptyString("title"),
        content = json.optNonEmptyString("content"),
        subContent = json.optNonEmptyString("subContent"),
        colors = parseTextColors(json),
    )
