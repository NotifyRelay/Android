package com.xzyht.notifyrelay.shared.ui.common.entry

import com.xzyht.notifyrelay.shared.ui.pages.licenses.parseLicenseSections
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 构建期生成数据的解析契约：两个解析器都输出同一套小节模型，不因单条异常整体失败。
 */
class InfoEntryParseTest {
    @Test
    fun parsePermissionSectionsKeepsTitleAndPurpose() {
        val json =
            """
            [
              {"id":"android.permission.INTERNET","title":"android.permission.INTERNET","purpose":"网络访问"},
              {"id":"auto_start","title":"自启动","purpose":"后台保活"}
            ]
            """.trimIndent()

        val sections = parsePermissionSections(json)

        assertEquals(1, sections.size)
        assertEquals("已申请的权限及用途", sections[0].title)
        assertEquals(2, sections[0].entries.size)
        assertEquals("自启动", sections[0].entries[1].title)
        assertEquals("后台保活", sections[0].entries[1].summary)
    }

    @Test
    fun parsePermissionSectionsSkipsEntriesWithoutId() {
        val sections = parsePermissionSections("""[{"purpose":"无标识"},{"id":"a","purpose":"有标识"}]""")

        assertEquals(listOf("a"), sections.single().entries.map { it.id })
    }

    @Test
    fun parsePermissionSectionsReturnsEmptyOnInvalidJson() {
        assertTrue(parsePermissionSections("not json").isEmpty())
        assertTrue(parsePermissionSections("").isEmpty())
    }

    @Test
    fun parseLicenseSectionsMapsLibrariesAndLicenses() {
        val json =
            """
            {
              "libraries":[
                {"uniqueId":"g:a","artifactVersion":"1.0","name":"A","licenses":["MIT"]}
              ],
              "licenses":{
                "MIT":{"name":"MIT License","url":"https://example.com/mit","spdxId":"MIT","hash":"MIT"}
              }
            }
            """.trimIndent()

        val sections = parseLicenseSections(json)

        assertEquals(listOf("第三方库", "许可协议"), sections.map { it.title })
        val library = sections[0].entries.single()
        assertEquals("A", library.title)
        assertTrue(library.summary.contains("版本 1.0"))
        assertTrue(library.summary.contains("MIT"))
        assertEquals("https://example.com/mit", sections[1].entries.single().url)
    }

    @Test
    fun parseLicenseSectionsReturnsEmptyOnInvalidJson() {
        assertTrue(parseLicenseSections("{}").isEmpty())
        assertTrue(parseLicenseSections("").isEmpty())
    }
}
