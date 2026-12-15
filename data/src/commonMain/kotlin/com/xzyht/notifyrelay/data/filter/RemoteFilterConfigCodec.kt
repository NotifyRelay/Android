package com.xzyht.notifyrelay.data.filter

import com.xzyht.notifyrelay.base.util.json.appJson
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * 远端过滤配置的 Rust 报文编码。
 *
 * 字段名、`filterMode` 数值映射与 `pkg|keyword` 条目序列化均为 Rust 契约，不可改动。
 */
internal object RemoteFilterConfigCodec {
    /** 过滤模式的持久化取值。 */
    const val MODE_NONE = "none"
    const val MODE_BLACK = "black"
    const val MODE_WHITE = "white"

    /** 条目序列化：`包名` 或 `包名|关键词`。 */
    fun serializeFilterEntry(
        packageName: String,
        keyword: String?,
    ): String = packageName + (keyword?.takeIf { it.isNotBlank() }?.let { "|$it" } ?: "")

    /**
     * 构建 Rust `setFilterConfig` 所需的 JSON。
     *
     * 默认组与自定义组按同一规则编号，顺序即分组下标；仅启用组进入 `packageGroups`。
     * 过滤名单只编码当前模式对应名单中已启用的条目。
     */
    fun buildConfigJson(
        filterMode: String,
        enablePackageGroupMapping: Boolean,
        enablePeerMode: Boolean,
        defaultPackageGroups: List<List<String>>,
        defaultGroupEnabled: List<Boolean>,
        customPackageGroups: List<List<String>>,
        customGroupEnabled: List<Boolean>,
        activeList: List<Pair<String, String?>>,
        activeEnabled: Set<String>,
        installedPackages: Set<String>,
    ): String {
        val packageGroupsArray = mutableListOf<JsonObject>()
        val groupEnabled = mutableMapOf<String, Boolean>()
        var groupIndex = 0

        // 默认组与自定义组按同一规则编号，顺序即分组下标
        val groupSources =
            listOf(
                defaultPackageGroups to defaultGroupEnabled,
                customPackageGroups to customGroupEnabled,
            )
        for ((groups, enabledFlags) in groupSources) {
            for ((index, group) in groups.withIndex()) {
                val enabled = enabledFlags.getOrNull(index) ?: true
                if (!enabled) continue
                packageGroupsArray.add(
                    buildJsonObject {
                        put("groupName", "group_" + groupIndex)
                        put("packages", JsonArray(group.map { JsonPrimitive(it) }))
                    },
                )
                groupEnabled["group_" + groupIndex] = true
                groupIndex++
            }
        }

        val filterModeNumber =
            when (filterMode) {
                MODE_WHITE -> 1
                MODE_BLACK -> 2
                else -> 0
            }

        val filterListArray =
            activeList
                .filter { activeEnabled.contains(serializeFilterEntry(it.first, it.second)) }
                .map { JsonPrimitive(serializeFilterEntry(it.first, it.second)) }

        val root =
            buildJsonObject {
                put("enablePackageGroupMapping", enablePackageGroupMapping)
                put("packageGroups", JsonArray(packageGroupsArray))
                put(
                    "groupEnabled",
                    JsonObject(groupEnabled.mapValues { (_, value) -> JsonPrimitive(value) }),
                )
                put("filterMode", JsonPrimitive(filterModeNumber))
                put("filterList", JsonArray(filterListArray))
                put("enablePeerMode", enablePeerMode)
                put("installedPackages", JsonArray(installedPackages.map { JsonPrimitive(it) }))
            }
        return appJson.encodeToString(JsonObject.serializer(), root)
    }
}
