package com.xzyht.notifyrelay.shared.ui.pages.licenses

import com.mikepenz.aboutlibraries.Libs
import com.xzyht.notifyrelay.shared.ui.common.entry.InfoEntry
import com.xzyht.notifyrelay.shared.ui.common.entry.InfoSection

/**
 * 解析构建期生成的 aboutlibraries.json。
 *
 * 数据由 AboutLibraries 的 Gradle 插件在构建期扫描依赖产生：库条目通过 `licenses`
 * 字段引用许可的哈希键，许可协议以哈希为键存放在顶层对象里。解析交给 aboutlibraries-core，
 * 本函数只做字段到 [InfoSection] 的映射；JSON 不可解析时返回空清单，不抛异常。
 *
 * 产物与权限说明共用 [InfoEntry] 与 [InfoSection]：许可页与权限页因此可以共用同一套渲染。
 *
 * @param json 构建期生成的 JSON 文本
 */
fun parseLicenseSections(json: String): List<InfoSection> {
    if (json.isBlank()) return emptyList()
    val libs =
        runCatching { Libs.Builder().withJson(json).build() }
            .getOrNull()
            ?: return emptyList()

    val licenses =
        libs.licenses
            .map { license ->
                InfoEntry(
                    id = license.hash,
                    title = license.name.ifBlank { license.hash },
                    summary = license.spdxId.orEmpty(),
                    detail =
                        listOfNotNull(
                            license.spdxId?.takeIf { it.isNotBlank() }?.let { "SPDX 标识：$it" },
                            license.url?.takeIf { it.isNotBlank() }?.let { "许可全文：$it" },
                            license.year?.takeIf { it.isNotBlank() }?.let { "年份：$it" },
                        ).joinToString("\n"),
                    url = license.url?.takeIf { it.isNotBlank() },
                )
            }.sortedBy { it.title.lowercase() }

    val libraries =
        libs.libraries
            .map { library ->
                val referenced = library.licenses.toList()
                InfoEntry(
                    id = library.uniqueId,
                    title = library.name.ifBlank { library.uniqueId },
                    summary =
                        listOfNotNull(
                            library.artifactVersion?.takeIf { it.isNotBlank() }?.let { "版本 $it" },
                            referenced
                                .map { it.spdxId?.takeIf { id -> id.isNotBlank() } ?: it.name }
                                .takeIf { it.isNotEmpty() }
                                ?.joinToString(" / "),
                        ).joinToString(" · "),
                    detail =
                        listOfNotNull(
                            "坐标：${library.uniqueId}",
                            library.description?.takeIf { it.isNotBlank() },
                            referenced.map { it.name }.takeIf { it.isNotEmpty() }?.let { "许可证：" + it.joinToString("、") },
                            library.website?.takeIf { it.isNotBlank() }?.let { "项目主页：$it" },
                        ).joinToString("\n"),
                    url = library.website?.takeIf { it.isNotBlank() } ?: referenced.firstOrNull()?.url,
                )
            }.sortedBy { it.title.lowercase() }

    return listOfNotNull(
        InfoSection("第三方库", "共 ${libraries.size} 项", libraries).takeIf { libraries.isNotEmpty() },
        InfoSection("许可协议", "共 ${licenses.size} 项", licenses).takeIf { licenses.isNotEmpty() },
    )
}
