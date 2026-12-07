package com.xzyht.notifyrelay.shared.ui.common.filetype

/**
 * 文件类型解析。
 *
 * 移植自 `@deepseek-ai/dsh-client-ui-primitives`（MIT，Copyright (c) 2026 DeepSeek）的
 * `FileTypeIcon.tsx` 的 `fileExtension` / `classifyFileType` 与 `code-file-types.ts` 的
 * `classifyCodeFileType`；判定顺序与原实现一致：代码文件名规则优先于传统文件类别规则，
 * 都未命中时归为 `other`。
 */
object FileTypeResolver {
    /** 传统文件类别的兜底值。 */
    const val OTHER = "other"

    /** 安卓安装包的类别名。 */
    const val APK = "apk"

    /** 三维模型文件的类别名。 */
    const val MODEL_3D = "model_3d"

    /**
     * 本项目追加的扩展名映射。
     *
     * 上游表未收录的扩展名；查表顺序与 [FileTypeTables.TRADITIONAL_EXTENSION_TYPES] 同级。
     */
    private val LOCAL_EXTENSION_TYPES: Map<String, String> =
        mapOf(
            "apk" to APK,
            "apks" to APK,
            "stl" to MODEL_3D,
            "obj" to MODEL_3D,
            "3ds" to MODEL_3D,
            "3mf" to MODEL_3D,
            "dae" to MODEL_3D,
            "fbx" to MODEL_3D,
            "gltf" to MODEL_3D,
            "glb" to MODEL_3D,
            "ply" to MODEL_3D,
            "step" to MODEL_3D,
            "stp" to MODEL_3D,
            "iges" to MODEL_3D,
            "igs" to MODEL_3D,
            "blend" to MODEL_3D,
            "usd" to MODEL_3D,
            "usda" to MODEL_3D,
            "usdc" to MODEL_3D,
            "usdz" to MODEL_3D,
            "amf" to MODEL_3D,
            "x3d" to MODEL_3D,
        )

    /** 取不区分大小写的 basename；两种路径分隔符都认。 */
    fun basename(path: String): String = path.substring(maxOf(path.lastIndexOf('/'), path.lastIndexOf('\\')) + 1)

    /** 取最后一个后缀（不含点）；没有点或路径以点结尾时返回空串。 */
    fun fileExtension(path: String): String {
        val name = basename(path)
        val dot = name.lastIndexOf('.')
        return if (dot < 0) "" else name.substring(dot + 1)
    }

    /**
     * 解析文件路径的文件类型。
     *
     * @param path 文件路径或文件名，两种分隔符都认。
     * @param flutterProject 该文件所属工程是否为 Flutter 工程；为 false 时 `.dart` 落到 dart 图标。
     * @returns 代码语言类型名或传统文件类别名，见 [FileTypeTables.CODE_FILE_TYPES] 与 [FileTypeGlyphData.GLYPHS]。
     */
    fun classify(
        path: String,
        flutterProject: Boolean = false,
    ): String {
        val name = basename(path).lowercase()
        val extension = fileExtension(name).lowercase()
        return classifyCodeFileType(name, extension, flutterProject)
            ?: FileTypeTables.TRADITIONAL_NAME_TYPES[name]
            ?: LOCAL_EXTENSION_TYPES[extension]
            ?: FileTypeTables.TRADITIONAL_EXTENSION_TYPES[extension]
            ?: OTHER
    }

    /** 是否为带专属全彩图标的代码语言类型。 */
    fun isCodeFileType(type: String): Boolean = type in FileTypeTables.CODE_FILE_TYPES

    /**
     * 按「完整文件名 → 前缀 → 后缀 → Flutter 上下文 → 扩展名」的顺序解析代码语言类型。
     *
     * @returns 命中时返回类型名，未命中返回 null，由传统文件类别规则接手。
     */
    private fun classifyCodeFileType(
        name: String,
        extension: String,
        flutterProject: Boolean,
    ): String? {
        FileTypeTables.FILE_NAME_TYPES[name]?.let { return it }
        for ((prefix, type) in FileTypeTables.FILE_NAME_PREFIX_TYPES) {
            if (name.startsWith(prefix)) return type
        }
        for ((suffixText, type) in FileTypeTables.FILE_NAME_SUFFIX_TYPES) {
            if (name.endsWith(suffixText)) return type
        }
        if (extension == "dart" && flutterProject) return "flutter"
        return FileTypeTables.EXTENSION_TYPES[extension]
    }
}
