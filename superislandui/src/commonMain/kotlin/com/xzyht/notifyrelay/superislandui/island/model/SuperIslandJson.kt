package com.xzyht.notifyrelay.superislandui.island.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

/** 超级岛报文解析配置：忽略未知字段；字段级宽松转换由本文件的序列化器承担。 */
internal val superIslandJson: Json = Json { ignoreUnknownKeys = true }

/**
 * 宽松字符串：复刻 Android JSONObject.optString 的取值语义。
 * - JSON null 取字面量 "null"；
 * - 字符串取原值，数字/布尔取字面量文本；
 * - 对象/数组取紧凑 JSON 文本；缺失由属性默认值处理。
 */
internal object LooseStringSerializer : KSerializer<String> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("LooseString", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): String {
        val element = (decoder as JsonDecoder).decodeJsonElement()
        return when {
            element is JsonNull -> "null"
            element is JsonPrimitive -> element.content
            else -> element.toString()
        }
    }

    override fun serialize(
        encoder: Encoder,
        value: String,
    ) {
        encoder.encodeString(value)
    }
}

/** 宽松整数：复刻 optInt 语义，按 Double 解析后截断，缺失或无法解析返回 null 由调用方取默认值。 */
internal object LooseIntSerializer : KSerializer<Int?> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("LooseInt", PrimitiveKind.INT)

    override fun deserialize(decoder: Decoder): Int? {
        val element = (decoder as JsonDecoder).decodeJsonElement()
        return (element as? JsonPrimitive)?.content?.toDoubleOrNull()?.toInt()
    }

    override fun serialize(
        encoder: Encoder,
        value: Int?,
    ) {
        encoder.encodeInt(value ?: 0)
    }
}

/** 宽松长整数：复刻 optLong 语义，字符串走 Double 截断，数字先按 Long 再按 Double 解析。 */
internal object LooseLongSerializer : KSerializer<Long?> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("LooseLong", PrimitiveKind.LONG)

    override fun deserialize(decoder: Decoder): Long? {
        val primitive = (decoder as JsonDecoder).decodeJsonElement() as? JsonPrimitive ?: return null
        if (primitive is JsonNull) return null
        return if (primitive.isString) {
            primitive.content.toDoubleOrNull()?.toLong()
        } else {
            primitive.content.toLongOrNull() ?: primitive.content.toDoubleOrNull()?.toLong()
        }
    }

    override fun serialize(
        encoder: Encoder,
        value: Long?,
    ) {
        encoder.encodeLong(value ?: 0L)
    }
}

/** 宽松布尔：复刻 optBoolean 语义，字符串仅忽略大小写的 true 为 true，其余原始类型严格解析。 */
internal object LooseBooleanSerializer : KSerializer<Boolean?> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("LooseBoolean", PrimitiveKind.BOOLEAN)

    override fun deserialize(decoder: Decoder): Boolean? {
        val primitive = (decoder as JsonDecoder).decodeJsonElement() as? JsonPrimitive ?: return null
        if (primitive is JsonNull) return null
        return if (primitive.isString) {
            primitive.content.equals("true", ignoreCase = true)
        } else {
            primitive.content.toBooleanStrictOrNull()
        }
    }

    override fun serialize(
        encoder: Encoder,
        value: Boolean?,
    ) {
        encoder.encodeBoolean(value ?: false)
    }
}
