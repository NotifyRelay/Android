package com.xzyht.notifyrelay.shared.ui.common.entry

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * 一条可阅读的条目：标题、摘要与展开后的正文。
 *
 * 权限说明与开源许可共用这一模型，列表、编号卡片与详情三处界面因此只需一套实现。
 *
 * @param id 稳定标识，列表项与详情页之间用它定位条目
 * @param title 展示名
 * @param summary 副标题，列表态与编号卡片可见
 * @param detail 展开后的正文，可含换行
 * @param url 外部链接；为 null 时条目不可跳转
 */
data class InfoEntry(
    val id: String,
    val title: String,
    val summary: String,
    val detail: String,
    val url: String? = null,
)

/**
 * 一组条目及其小节文案。
 *
 * 权限说明只有一组，开源许可分「第三方库」与「许可协议」两组；两组数据走同一套渲染。
 *
 * @param title 小节标题
 * @param description 小节说明
 * @param entries 条目
 */
data class InfoSection(
    val title: String,
    val description: String,
    val entries: List<InfoEntry>,
)

/**
 * 解析构建期生成的权限说明 JSON。
 *
 * 格式为 `[{"id": "...", "title": "...", "purpose": "..."}]`，由 :app 的
 * generatePermissionNotes 任务合并 AndroidManifest.xml 的权限注释与 app/permissions.json 后产出。
 * 单条对象缺 id 时跳过该条，整体不可解析时返回空清单。
 *
 * @param json 构建期生成的 JSON 文本
 */
fun parsePermissionSections(json: String): List<InfoSection> {
    val array = runCatching { Json.parseToJsonElement(json).jsonArray }.getOrNull() ?: return emptyList()
    val entries =
        array.mapNotNull { element ->
            val obj = runCatching { element.jsonObject }.getOrNull() ?: return@mapNotNull null
            val id = obj.text("id")
            if (id.isBlank()) return@mapNotNull null
            val purpose = obj.text("purpose")
            InfoEntry(
                id = id,
                title = obj.text("title").ifBlank { id },
                summary = purpose,
                detail = purpose,
            )
        }
    if (entries.isEmpty()) return emptyList()
    return listOf(InfoSection("已申请的权限及用途", "", entries))
}

/** 读取可选字符串字段；缺失或非字符串时返回空串。 */
internal fun JsonObject.text(key: String): String = runCatching { this[key]?.jsonPrimitive?.content }.getOrNull().orEmpty()
