package com.xzyht.notifyrelay.shared.ui.common.filetype

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.shared.generated.resources.Res
import com.xzyht.notifyrelay.shared.generated.resources.file_type_angular
import com.xzyht.notifyrelay.shared.generated.resources.file_type_apk
import com.xzyht.notifyrelay.shared.generated.resources.file_type_c
import com.xzyht.notifyrelay.shared.generated.resources.file_type_clojure
import com.xzyht.notifyrelay.shared.generated.resources.file_type_cmake
import com.xzyht.notifyrelay.shared.generated.resources.file_type_cpp
import com.xzyht.notifyrelay.shared.generated.resources.file_type_csharp
import com.xzyht.notifyrelay.shared.generated.resources.file_type_css
import com.xzyht.notifyrelay.shared.generated.resources.file_type_dart
import com.xzyht.notifyrelay.shared.generated.resources.file_type_docker
import com.xzyht.notifyrelay.shared.generated.resources.file_type_elixir
import com.xzyht.notifyrelay.shared.generated.resources.file_type_env
import com.xzyht.notifyrelay.shared.generated.resources.file_type_erlang
import com.xzyht.notifyrelay.shared.generated.resources.file_type_flutter
import com.xzyht.notifyrelay.shared.generated.resources.file_type_git
import com.xzyht.notifyrelay.shared.generated.resources.file_type_go
import com.xzyht.notifyrelay.shared.generated.resources.file_type_graphql
import com.xzyht.notifyrelay.shared.generated.resources.file_type_haskell
import com.xzyht.notifyrelay.shared.generated.resources.file_type_ini
import com.xzyht.notifyrelay.shared.generated.resources.file_type_java
import com.xzyht.notifyrelay.shared.generated.resources.file_type_javascript
import com.xzyht.notifyrelay.shared.generated.resources.file_type_json
import com.xzyht.notifyrelay.shared.generated.resources.file_type_kotlin
import com.xzyht.notifyrelay.shared.generated.resources.file_type_lua
import com.xzyht.notifyrelay.shared.generated.resources.file_type_makefile
import com.xzyht.notifyrelay.shared.generated.resources.file_type_model_3d
import com.xzyht.notifyrelay.shared.generated.resources.file_type_node
import com.xzyht.notifyrelay.shared.generated.resources.file_type_objective_c
import com.xzyht.notifyrelay.shared.generated.resources.file_type_perl
import com.xzyht.notifyrelay.shared.generated.resources.file_type_php
import com.xzyht.notifyrelay.shared.generated.resources.file_type_powershell
import com.xzyht.notifyrelay.shared.generated.resources.file_type_protobuf
import com.xzyht.notifyrelay.shared.generated.resources.file_type_python
import com.xzyht.notifyrelay.shared.generated.resources.file_type_r
import com.xzyht.notifyrelay.shared.generated.resources.file_type_react
import com.xzyht.notifyrelay.shared.generated.resources.file_type_ruby
import com.xzyht.notifyrelay.shared.generated.resources.file_type_rust
import com.xzyht.notifyrelay.shared.generated.resources.file_type_scala
import com.xzyht.notifyrelay.shared.generated.resources.file_type_shell
import com.xzyht.notifyrelay.shared.generated.resources.file_type_solidity
import com.xzyht.notifyrelay.shared.generated.resources.file_type_sql
import com.xzyht.notifyrelay.shared.generated.resources.file_type_svelte
import com.xzyht.notifyrelay.shared.generated.resources.file_type_swift
import com.xzyht.notifyrelay.shared.generated.resources.file_type_toml
import com.xzyht.notifyrelay.shared.generated.resources.file_type_typescript
import com.xzyht.notifyrelay.shared.generated.resources.file_type_vue
import com.xzyht.notifyrelay.shared.generated.resources.file_type_wasm
import com.xzyht.notifyrelay.shared.generated.resources.file_type_xml
import com.xzyht.notifyrelay.shared.generated.resources.file_type_yaml
import com.xzyht.notifyrelay.shared.generated.resources.file_type_zig
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import top.yukonga.miuix.kmp.basic.Icon

/**
 * 文件类型图标。
 *
 * 代码语言类型用带专属配色的矢量资源（`composeResources/drawable/file_type_*.xml`）；
 * 传统类别（图片、文档、表格、音视频等）用 [FileTypeGlyphData] 的路径在运行时构建矢量，
 * 底形按类别取专属配色，折角与标记取白色。两类图标自带配色，用 [Image] 保留源色；
 * 单色字形资源（三维模型）走 [Icon]，按内容色着色。表现与
 * `@deepseek-ai/dsh-client-ui-primitives` 的 `FileTypeIcon` 一致。
 *
 * @param path 文件路径或文件名；两种路径分隔符都认。
 * @param modifier 外层修饰符。
 * @param iconSize 图标边长，默认 20dp。
 * @param flutterProject 文件所属工程是否为 Flutter 工程。
 */
@Composable
fun FileTypeIcon(
    path: String,
    modifier: Modifier = Modifier,
    iconSize: Dp = 20.dp,
    flutterProject: Boolean = false,
) {
    val type = remember(path, flutterProject) { FileTypeResolver.classify(path, flutterProject) }
    FileTypeIcon(type = type, modifier = modifier, iconSize = iconSize)
}

/**
 * 按已解析的类型渲染文件图标。
 *
 * @param type [FileTypeResolver.classify] 的返回值。
 * @param modifier 外层修饰符。
 * @param iconSize 图标边长。
 */
@Composable
fun FileTypeIcon(
    type: String,
    modifier: Modifier = Modifier,
    iconSize: Dp = 20.dp,
) {
    val colored = CODE_ICON_RESOURCES[type]
    val monochrome = MONOCHROME_ICON_RESOURCES[type]
    if (colored != null) {
        Image(
            painter = painterResource(colored),
            contentDescription = null,
            modifier = modifier.size(iconSize),
        )
    } else if (monochrome != null) {
        Icon(
            painter = painterResource(monochrome),
            contentDescription = null,
            modifier = modifier.size(iconSize),
        )
    } else {
        val vector = traditionalVector(type)
        Image(
            imageVector = vector,
            contentDescription = null,
            modifier = modifier.size(iconSize),
        )
    }
}

/** 传统类别在运行时构建的矢量：底形 + 折角 + 类别标记，颜色取主题。 */
@Composable
private fun traditionalVector(type: String): ImageVector {
    val foreground = CATEGORY_COLORS[type] ?: CATEGORY_COLORS.getValue(FileTypeResolver.OTHER)
    val glyph = FileTypeGlyphData.GLYPHS[type] ?: FileTypeGlyphData.GLYPHS.getValue(FileTypeResolver.OTHER)
    return remember(type, foreground) { buildTraditionalVector(glyph, foreground, GLYPH_ON_COLOR) }
}

/** 28×28 视口的传统字形。 */
private fun buildTraditionalVector(
    glyph: FileTypeGlyphData.Glyph,
    foreground: Color,
    muted: Color,
): ImageVector =
    ImageVector
        .Builder(
            name = "FileTypeGlyph",
            defaultWidth = 28.dp,
            defaultHeight = 28.dp,
            viewportWidth = 28f,
            viewportHeight = 28f,
        ).apply {
            addPath(addPathNodes(FileTypeGlyphData.FILE_BODY), fill = SolidColor(foreground))
            addPath(
                addPathNodes(FileTypeGlyphData.FILE_FOLD),
                fill = SolidColor(if (glyph.mutedFold) muted else foreground.copy(alpha = FOLD_ALPHA)),
            )
            for (mark in glyph.marks) {
                if (mark.stroked) {
                    addPath(addPathNodes(mark.pathData), stroke = SolidColor(muted), strokeLineWidth = mark.strokeWidth)
                } else {
                    addPath(addPathNodes(mark.pathData), fill = SolidColor(muted))
                }
            }
        }.build()

/** 标记与折角使用的前景色，与上游白色文档图形一致。 */
private val GLYPH_ON_COLOR: Color = Color.White

/** 折角在底形上的不透明度，与上游 `fillOpacity=".7"` 一致。 */
private const val FOLD_ALPHA = 0.7f

/**
 * 传统类别的专属配色，取自上游 `FileTypeIcon.module.css` 的类别色板。
 * 颜色属于内容而非主题装饰，因此不随 Miuix 主题变化。
 */
private val CATEGORY_COLORS: Map<String, Color> =
    mapOf(
        "code" to Color(0xFF4D6BFF),
        "excel" to Color(0xFF30A46C),
        "folder" to Color(0xFFFFB224),
        "html" to Color(0xFF4D6BFF),
        "image" to Color(0xFF8B76F6),
        "markdown" to Color(0xFF4D6BFF),
        "other" to Color(0xFF8C93B0),
        "pdf" to Color(0xFFE5484D),
        "ppt" to Color(0xFFFFA02A),
        "video" to Color(0xFF8B76F6),
        "word" to Color(0xFF6E8DFF),
    )

/**
 * 单色字形资源。
 *
 * 按主题前景色着色，深浅主题下都可见；与 [CODE_ICON_RESOURCES] 的全彩图标区分。
 */
private val MONOCHROME_ICON_RESOURCES: Map<String, DrawableResource> =
    mapOf(
        FileTypeResolver.MODEL_3D to Res.drawable.file_type_model_3d,
    )

/** 有专属全彩资源的代码语言类型。 */
private val CODE_ICON_RESOURCES: Map<String, DrawableResource> =
    mapOf(
        "angular" to Res.drawable.file_type_angular,
        FileTypeResolver.APK to Res.drawable.file_type_apk,
        "c" to Res.drawable.file_type_c,
        "clojure" to Res.drawable.file_type_clojure,
        "cmake" to Res.drawable.file_type_cmake,
        "cpp" to Res.drawable.file_type_cpp,
        "csharp" to Res.drawable.file_type_csharp,
        "css" to Res.drawable.file_type_css,
        "dart" to Res.drawable.file_type_dart,
        "docker" to Res.drawable.file_type_docker,
        "elixir" to Res.drawable.file_type_elixir,
        "env" to Res.drawable.file_type_env,
        "erlang" to Res.drawable.file_type_erlang,
        "flutter" to Res.drawable.file_type_flutter,
        "git" to Res.drawable.file_type_git,
        "go" to Res.drawable.file_type_go,
        "graphql" to Res.drawable.file_type_graphql,
        "haskell" to Res.drawable.file_type_haskell,
        "ini" to Res.drawable.file_type_ini,
        "java" to Res.drawable.file_type_java,
        "javascript" to Res.drawable.file_type_javascript,
        "json" to Res.drawable.file_type_json,
        "kotlin" to Res.drawable.file_type_kotlin,
        "lua" to Res.drawable.file_type_lua,
        "makefile" to Res.drawable.file_type_makefile,
        "node" to Res.drawable.file_type_node,
        "objective-c" to Res.drawable.file_type_objective_c,
        "perl" to Res.drawable.file_type_perl,
        "php" to Res.drawable.file_type_php,
        "powershell" to Res.drawable.file_type_powershell,
        "protobuf" to Res.drawable.file_type_protobuf,
        "python" to Res.drawable.file_type_python,
        "r" to Res.drawable.file_type_r,
        "react" to Res.drawable.file_type_react,
        "ruby" to Res.drawable.file_type_ruby,
        "rust" to Res.drawable.file_type_rust,
        "scala" to Res.drawable.file_type_scala,
        "shell" to Res.drawable.file_type_shell,
        "solidity" to Res.drawable.file_type_solidity,
        "sql" to Res.drawable.file_type_sql,
        "svelte" to Res.drawable.file_type_svelte,
        "swift" to Res.drawable.file_type_swift,
        "toml" to Res.drawable.file_type_toml,
        "typescript" to Res.drawable.file_type_typescript,
        "vue" to Res.drawable.file_type_vue,
        "wasm" to Res.drawable.file_type_wasm,
        "xml" to Res.drawable.file_type_xml,
        "yaml" to Res.drawable.file_type_yaml,
        "zig" to Res.drawable.file_type_zig,
    )
