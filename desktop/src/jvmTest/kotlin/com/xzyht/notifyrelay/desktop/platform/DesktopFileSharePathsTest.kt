package com.xzyht.notifyrelay.desktop.platform

import com.xzyht.notifyrelay.desktop.platform.file.localFileOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 外部来源项折算本地文件的用例。 */
class DesktopFileSharePathsTest {
    @Test
    fun file_URI_折成绝对路径() {
        val file = localFileOf("file:/C:/Users/WINDOWS/a.txt")
        assertNotNull(file)
        assertEquals("a.txt", file.name)
        assertTrue(file.isAbsolute)
    }

    @Test
    fun 单斜杠与三斜杠_URI_折成同一路径() {
        val single = localFileOf("file:/C:/Users/a.txt")
        val triple = localFileOf("file:///C:/Users/a.txt")
        assertNotNull(single)
        assertNotNull(triple)
        assertEquals(single.absolutePath, triple.absolutePath)
    }

    @Test
    fun URI_百分号编码按名还原() {
        val file = localFileOf("file:/C:/Users/a%20b/%E4%B8%AD%E6%96%87.txt")
        assertNotNull(file)
        assertEquals("中文.txt", file.name)
    }

    @Test
    fun 绝对路径原样保留() {
        assertEquals("C:\\Users\\a.txt", localFileOf("C:\\Users\\a.txt")?.path)
    }

    @Test
    fun 空白项与非法_URI_返回_null() {
        assertNull(localFileOf(""))
        assertNull(localFileOf("   "))
        assertNull(localFileOf("file:"))
        assertNull(localFileOf("file://otherhost/share/a.txt"))
    }
}
