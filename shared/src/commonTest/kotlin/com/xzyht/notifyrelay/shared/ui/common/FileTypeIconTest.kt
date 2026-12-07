package com.xzyht.notifyrelay.shared.ui.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.shared.ui.common.filetype.FileTypeGlyphData
import com.xzyht.notifyrelay.shared.ui.common.filetype.FileTypeResolver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 文件类型解析与字形数据的基本契约。
 */
class FileTypeIconTest {
    @Test
    fun classifyMatchesUpstreamPriority() {
        assertEquals("image", FileTypeResolver.classify("a.png"))
        assertEquals("typescript", FileTypeResolver.classify("a.ts"))
        assertEquals("kotlin", FileTypeResolver.classify("Main.kt"))
        assertEquals("docker", FileTypeResolver.classify("Dockerfile"))
        assertEquals("docker", FileTypeResolver.classify("Dockerfile.dev"))
        assertEquals("node", FileTypeResolver.classify("package.json"))
        assertEquals("angular", FileTypeResolver.classify("x.component.ts"))
        assertEquals("markdown", FileTypeResolver.classify("README.md"))
        assertEquals("other", FileTypeResolver.classify("a.unknownext"))
        assertEquals(FileTypeResolver.APK, FileTypeResolver.classify("app.apk"))
        assertEquals(FileTypeResolver.APK, FileTypeResolver.classify("app.apks"))
        assertEquals(FileTypeResolver.APK, FileTypeResolver.classify("/a/b/APP.APK"))
        assertEquals(FileTypeResolver.MODEL_3D, FileTypeResolver.classify("part.stl"))
        assertEquals(FileTypeResolver.MODEL_3D, FileTypeResolver.classify("scene.glb"))
        assertEquals(FileTypeResolver.MODEL_3D, FileTypeResolver.classify("a/b/model.OBJ"))
    }

    @Test
    fun codesAreRecognisedAsCodeFileTypes() {
        assertTrue(FileTypeResolver.isCodeFileType("kotlin"))
        assertTrue(FileTypeResolver.isCodeFileType("objective-c"))
        assertTrue(!FileTypeResolver.isCodeFileType("image"))
    }

    @Test
    fun everyGlyphPathParsesToNodes() {
        for ((name, glyph) in FileTypeGlyphData.GLYPHS) {
            assertTrue(addPathNodes(FileTypeGlyphData.FILE_BODY).isNotEmpty(), "底形为空: $name")
            assertTrue(addPathNodes(FileTypeGlyphData.FILE_FOLD).isNotEmpty(), "折角为空: $name")
            for (mark in glyph.marks) {
                assertTrue(addPathNodes(mark.pathData).isNotEmpty(), "标记路径为空: $name")
            }
        }
    }

    @Test
    fun otherFallbackHasBaseShape() {
        val glyph = FileTypeGlyphData.GLYPHS.getValue(FileTypeResolver.OTHER)
        assertTrue(glyph.marks.isEmpty())
        assertTrue(glyph.mutedFold)
        // 兜底图标只靠底形与折角，两者都必须能解析出节点
        val vector =
            ImageVector
                .Builder("Fallback", 28.dp, 28.dp, 28f, 28f)
                .apply {
                    addPath(addPathNodes(FileTypeGlyphData.FILE_BODY), fill = SolidColor(Color.Black))
                    addPath(addPathNodes(FileTypeGlyphData.FILE_FOLD), fill = SolidColor(Color.Gray))
                }.build()
        assertEquals(2, vector.root.size)
    }
}
