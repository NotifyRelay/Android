package notifyrelay.data.database.history

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import notifyrelay.base.SuperIslandVolatileFields
import notifyrelay.base.util.sha256

/**
 * 超级岛历史条目的**事件身份**计算。
 *
 * 历史记录的是「发生过什么」：同一次活动反复上报应当合并成一条，活动内容真正变化才另起一条。
 * 判断依据是下面六项的组合，其中参数原文先做归一化——把随活动推进的字段
 * （进度、计时误差等，清单见 [SuperIslandVolatileFields]）替换为占位值，
 * 使「进度从 40% 走到 60%」不构成新事件。
 *
 * 归一化只影响指纹，不影响入库的参数原文：历史详情展示的仍是最后一次上报的真实参数。
 */
object SuperIslandContentFingerprint {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * 计算事件身份。
     *
     * @param sourceDeviceUuid 来源设备 UUID。
     * @param originalPackage 原始包名。
     * @param mappedPackage 映射后包名。
     * @param featureId 特征 ID。
     * @param title 标题。
     * @param text 正文。
     * @param paramV2Raw 参数原文。
     * @returns 定长十六进制摘要。
     */
    fun of(
        sourceDeviceUuid: String?,
        originalPackage: String?,
        mappedPackage: String?,
        featureId: String?,
        title: String?,
        text: String?,
        paramV2Raw: String?,
    ): String =
        sha256(
            listOf(
                sourceDeviceUuid.orEmpty(),
                originalPackage.orEmpty(),
                mappedPackage.orEmpty(),
                featureId.orEmpty(),
                title.orEmpty(),
                text.orEmpty(),
                normalize(paramV2Raw),
            ).joinToString(SEPARATOR),
        )

    /**
     * 把参数中的易变字段替换为占位值。
     *
     * 解析失败时原样返回：宁可多存一条历史，也不能把内容不同的两次事件误判成同一次。
     *
     * @param paramV2Raw 参数原文。
     * @returns 归一化后的文本；入参为空或不可解析时为原文。
     */
    fun normalize(paramV2Raw: String?): String {
        if (paramV2Raw.isNullOrBlank()) return ""
        val element = runCatching { json.parseToJsonElement(paramV2Raw) }.getOrNull() ?: return paramV2Raw
        val normalized = replaceVolatile(element, emptyList(), SuperIslandVolatileFields.PATHS)
        return runCatching { json.encodeToString(JsonElement.serializer(), normalized) }.getOrDefault(paramV2Raw)
    }

    /**
     * 递归替换命中易变路径叶子的值。
     *
     * 匹配按**路径后缀**进行，因此同一模式对任意嵌套深度都成立：参数里的岛分区结构常以
     * param_island.bigIslandArea 这类形式层层展开，按绝对路径列举会随模板变化而失效。
     *
     * @param element 当前节点。
     * @param path 从根到当前节点的键路径；数组元素不贡献路径段。
     * @param patterns 易变字段路径模式，星号匹配任意单段。
     * @returns 替换后的节点。
     */
    private fun replaceVolatile(
        element: JsonElement,
        path: List<String>,
        patterns: List<String>,
    ): JsonElement =
        when (element) {
            is JsonObject ->
                JsonObject(
                    element.mapValues { (key, value) ->
                        replaceVolatile(value, path + key, patterns)
                    },
                )

            is JsonArray -> JsonArray(element.map { replaceVolatile(it, path, patterns) })
            else -> if (matchesAny(path, patterns)) JsonPrimitive(SuperIslandVolatileFields.PLACEHOLDER) else element
        }

    /** 叶子路径是否命中任一模式（按后缀比较）。 */
    private fun matchesAny(
        path: List<String>,
        patterns: List<String>,
    ): Boolean {
        if (path.isEmpty()) return false
        return patterns.any { pattern -> matchesSuffix(path, pattern.split(PATH_SEPARATOR)) }
    }

    /** 模式是否与路径的全部尾段逐段相等；模式中的星号匹配任意单段。 */
    private fun matchesSuffix(
        path: List<String>,
        pattern: List<String>,
    ): Boolean {
        if (pattern.size > path.size) return false
        val offset = path.size - pattern.size
        return pattern.withIndex().all { (index, segment) ->
            segment == WILDCARD || segment == path[offset + index]
        }
    }

    /** 字段之间的分隔符；取控制字符，避免与内容中的可见字符冲突。 */
    private const val SEPARATOR = "\u0001"

    /** 路径模式的分段符。 */
    private const val PATH_SEPARATOR = "."

    /** 路径模式中的单段通配符。 */
    private const val WILDCARD = "*"
}
