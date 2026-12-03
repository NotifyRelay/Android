package notifyrelay.desktop.overlay

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import com.sun.jna.Pointer
import github.xzynine.superislandui.floating.common.LocalSuperIslandImageLoader
import github.xzynine.superislandui.model.core.parseParamV2
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import notifyrelay.desktop.overlay.scene.OverlaySceneRecorder
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorInfo
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import java.io.File
import kotlin.test.Test
import kotlin.test.assertNotNull

/**
 * 开发工具：把一份超级岛数据渲染成预览图，用于和厂商模板逐像素对齐。
 *
 * 数据由系统属性 islandJson 指定的 JSON 文件提供，结构为 paramV2Raw（param_v2 原文）
 * 与 pics（图片键到 http 地址或 data URL 的映射）两个字段。图片按渲染需要取字节，
 * 不在渲染前预取；预览图输出到 desktop/build/superisland-preview/，含收起态与展开态两帧。
 * 未给路径或文件不存在时跳过，不判失败。
 */
class SuperIslandPreviewTool {
    /** 要渲染的岛数据。 */
    private data class IslandData(
        val label: String,
        val paramV2Raw: String,
        val pics: Map<String, String>,
    )

    @Test
    fun renderPreviews() {
        val data = readIsland() ?: return
        // 导入即校验载荷可解析，避免把无法解析的数据渲染成空白后误判为对齐问题
        assertNotNull(parseParamV2(data.paramV2Raw), "导入的岛数据无法解析: " + data.label)

        val outDir = File("build/superisland-preview").apply { mkdirs() }
        render(data, outDir, "collapsed", expanded = false)
        render(data, outDir, "expanded", expanded = true)
        println("PREVIEW => " + outDir.absolutePath)
    }

    /** 读取 islandJson 指向的 JSON 文件。 */
    private fun readIsland(): IslandData? {
        val path = System.getProperty("islandJson")?.takeIf { it.isNotBlank() }
        if (path == null) {
            println("SKIP => 未指定岛数据文件，用法：-DislandJson=<json 路径>")
            return null
        }
        val file = File(path)
        if (!file.isFile) {
            println("SKIP => 岛数据文件不存在: " + file.absolutePath)
            return null
        }
        val json = Json.parseToJsonElement(file.readText()).jsonObject
        val raw = json["paramV2Raw"]?.jsonPrimitive?.content
        if (raw.isNullOrBlank()) {
            println("SKIP => 岛数据文件缺少 paramV2Raw: " + file.absolutePath)
            return null
        }
        val pics =
            json["pics"]?.jsonObject?.mapValues { it.value.jsonPrimitive.content } ?: emptyMap()
        return IslandData(label = file.name, paramV2Raw = raw, pics = pics)
    }

    /** 渲染一帧并写出 PNG。 */
    private fun render(
        data: IslandData,
        outDir: File,
        name: String,
        expanded: Boolean,
    ) {
        val entry =
            SuperIslandEntry(
                sourceKey = "preview-" + name,
                deviceName = "预览",
                title = null,
                text = null,
                paramV2Raw = data.paramV2Raw,
                pics = data.pics.ifEmpty { null },
                business = parseParamV2(data.paramV2Raw)?.business,
            )
        if (expanded) SuperIslandExpansionHolder.stateFor(entry.sourceKey).expand()
        val width = 420
        val height = if (expanded) 260 else 120
        val recorder =
            OverlaySceneRecorder(
                widthDp = width,
                heightDp = height,
                coroutineContext = Dispatchers.Default,
            ) {
                CompositionLocalProvider(
                    LocalSuperIslandImageLoader provides { url -> DesktopSuperIslandImages.load(url) },
                ) {
                    Box(Modifier.fillMaxSize()) {
                        SuperIslandCard(entry = entry, interactiveEnabled = false, regions = null)
                    }
                }
            }
        var last: ByteArray? = null
        var frameWidth = 0
        var frameHeight = 0
        repeat(30) {
            recorder.render(System.nanoTime()) { frame ->
                val buf = ByteArray(frame.byteCount)
                Pointer(frame.address).read(0, buf, 0, frame.byteCount)
                last = buf
                frameWidth = frame.width
                frameHeight = frame.height
            }
            Thread.sleep(40)
        }
        recorder.close()
        val pixels = last ?: return
        val info =
            ImageInfo(
                ColorInfo(ColorType.BGRA_8888, ColorAlphaType.UNPREMUL, ColorSpace.sRGB),
                frameWidth,
                frameHeight,
            )
        val image = Image.makeRaster(info, pixels, frameWidth * 4)
        val file = File(outDir, name + ".png")
        file.writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        println("PREVIEW => " + file.absolutePath + " (" + data.label + ")")
    }
}
