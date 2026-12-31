package com.xzyht.notifyrelay.data

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** Set<String> 与 JSON 数组字符串之间的编解码，使用 kotlinx.serialization 的 JSON 解析器。 */
internal object StringSetJsonCodec {
    private val json = Json
    private val listSerializer = ListSerializer(String.serializer())

    /** 将字符串集合编码为 JSON 数组字符串，元素顺序与原集合迭代顺序一致。 */
    fun encode(values: Set<String>): String = json.encodeToString(listSerializer, values.toList())

    /**
     * 解析 JSON 数组字符串为字符串集合（保持数组顺序）。
     * 空串或 null 字面量返回 null，格式不合法时抛出 IllegalArgumentException。
     */
    fun decode(jsonText: String): Set<String>? {
        val text = jsonText.trim()
        if (text.isEmpty() || text == "null") return null
        return try {
            json.decodeFromString(listSerializer, text).toCollection(LinkedHashSet())
        } catch (e: Exception) {
            throw IllegalArgumentException("JSON 数组解析失败", e)
        }
    }
}
