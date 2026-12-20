package com.xzyht.notifyrelay.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.xzyht.notifyrelay.shared.ui.guide.GuideResources
import com.xzyht.notifyrelay.shared.ui.guide.LocalGuideResources

/**
 * 为 [content] 提供信息页所需的资源。
 *
 * 桌面端没有 Android 的 res/raw，构建期生成的 aboutlibraries.json 作为 classpath 资源
 * 随 jar 分发，按固定资源名读取；权限说明是 Android 概念，桌面端不提供，
 * 因此读取返回 null，对应入口也不在关于页渲染。
 *
 * @param content 需要读取资源的内容
 */
@Composable
fun ProvideDesktopGuideResources(content: @Composable () -> Unit) {
    val resources =
        GuideResources(
            readRawText = { name ->
                when (name) {
                    "aboutlibraries" -> readClasspathText("/aboutlibraries.json")
                    else -> null
                }
            },
            drawablePainter = { null },
        )
    CompositionLocalProvider(LocalGuideResources provides resources, content = content)
}

/** 读取类路径文本资源；不存在或读取失败返回 null。 */
private fun readClasspathText(path: String): String? =
    runCatching {
        object {}
            .javaClass
            .getResourceAsStream(path)
            ?.bufferedReader()
            ?.use { it.readText() }
    }.getOrNull()
