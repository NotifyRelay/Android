package com.xzyht.notifyrelay.shared.ui.pages.remoteapps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp

/**
 * 应用图标缓存：按包名加载并缓存位图，已缓存的包名不重复加载。
 *
 * @param apps 当前应用列表；变化时对未缓存的包名调用 [load]。
 * @param load 加载指定包名的图标；异常由调用方处理。
 * @returns 包名到图标的缓存表，供网格条目读取。
 */
@Composable
fun <T> rememberAppsIconCache(
    apps: List<T>,
    packageNameOf: (T) -> String,
    load: suspend (String) -> ImageBitmap?,
): MutableMap<String, ImageBitmap?> {
    val iconCache = remember { mutableStateMapOf<String, ImageBitmap?>() }
    LaunchedEffect(apps) {
        apps.forEach { app ->
            val packageName = packageNameOf(app)
            if (!iconCache.containsKey(packageName)) {
                iconCache[packageName] = runCatching { load(packageName) }.getOrNull()
            }
        }
    }
    return iconCache
}

/**
 * 应用网格：统一网格列数、间距、内容内边距与条目排布。
 *
 * @param content 网格条目内容，使用 [LazyGridScope] 的 items/item 构建。
 */
@Composable
fun AppsGrid(content: LazyGridScope.() -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 80.dp),
        contentPadding = AppsGridContentPadding,
        horizontalArrangement = Arrangement.spacedBy(AppsGridHorizontalSpacing),
        verticalArrangement = Arrangement.spacedBy(AppsGridVerticalSpacing),
        content = content,
    )
}
