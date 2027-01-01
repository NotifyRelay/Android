package com.xzyht.notifyrelay.superislandui.island.model

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.put

// 复现 Android 内置 JSONObject 的 putOpt(name, value) 语义：value 为 null 时不写入该键（缺失即等价）；
// 与 put(name, null) 的「删除键」语义不同，后者由调用方显式删除（本文件不提供，构建期从不写 null）。
fun JsonObjectBuilder.putOpt(
    key: String,
    value: String?,
) {
    if (value != null) put(key, value)
}

fun JsonObjectBuilder.putOpt(
    key: String,
    value: Int?,
) {
    if (value != null) put(key, value)
}

fun JsonObjectBuilder.putOpt(
    key: String,
    value: Boolean?,
) {
    if (value != null) put(key, value)
}

fun JsonObjectBuilder.putOpt(
    key: String,
    value: JsonElement?,
) {
    if (value != null) put(key, value)
}

// 以紧凑 JSON 文本输出，字节与 Android 运行时内置 JSONObject 一致：
// - 键序：两者均为插入序（平台实现为 LinkedHashMap，kotlinx JsonObject 亦保序）；
// - 转义：平台实现（AOSP JSONStringer.string）额外把 "/" 写成 "\/"，kotlinx 默认不转义；
//   其余集合一致（"、\、U+0000–U+001F 的 \b \t \n \f \r 短转义与 \u00XX 小写十六进制）；
// - 数字：调用方只写 Int/Long/Boolean/String，平台 numberToString 与 JsonPrimitive 文本一致。
// 紧凑 JSON 的结构字符为 {}[],:，裸 "/" 只可能出现在字符串字面量内，故全文替换不影响结构。
fun JsonElement.toOrgJsonString(): String = toString().replace("/", "\\/")
