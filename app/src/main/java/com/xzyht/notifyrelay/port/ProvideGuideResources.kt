package com.xzyht.notifyrelay.port

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import com.xzyht.notifyrelay.R
import com.xzyht.notifyrelay.shared.ui.guide.GuideResources
import com.xzyht.notifyrelay.shared.ui.guide.LocalGuideResources

/** 为 [content] 提供引导页与信息页所需的平台资源。 */
@Composable
fun ProvideGuideResources(content: @Composable () -> Unit) {
    val platformResources = LocalResources.current
    val resources =
        GuideResources(
            readRawText = { name ->
                val id =
                    when (name) {
                        // 构建期汇总的权限说明（Manifest 注释 + 非声明式权限清单）
                        "permission_notes" -> R.raw.permission_notes
                        // 构建期扫描依赖生成的开源许可数据
                        "aboutlibraries" -> R.raw.aboutlibraries
                        else -> 0
                    }
                if (id == 0) {
                    null
                } else {
                    runCatching {
                        platformResources
                            .openRawResource(id)
                            .bufferedReader()
                            .use { it.readText() }
                    }.getOrNull()
                }
            },
            drawablePainter = { name ->
                val id = if (name == "guide_icon_arrow") R.drawable.guide_icon_arrow else 0
                if (id == 0) null else painterResource(id)
            },
        )
    CompositionLocalProvider(LocalGuideResources provides resources, content = content)
}
