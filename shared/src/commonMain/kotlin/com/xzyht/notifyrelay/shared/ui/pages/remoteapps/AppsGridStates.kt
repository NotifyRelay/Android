package com.xzyht.notifyrelay.shared.ui.pages.remoteapps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.shared.ui.common.filetype.FileTypeIcon
import com.xzyht.notifyrelay.shared.ui.common.filetype.FileTypeResolver
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 应用网格的三类空态共用的垂直排布：图标、间距、说明文字或操作。 */
@Composable
private fun CenteredNotice(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) { content() }
    }
}

/**
 * 应用网格的加载失败态：图标 + 错误文本，可选重试。
 *
 * @param message 失败说明，直接取自状态的 error 字段。
 * @param onRetry 重试动作；为 null 时不显示按钮。
 */
@Composable
fun AppsErrorState(
    message: String,
    onRetry: (() -> Unit)? = null,
) {
    val colorScheme = MiuixTheme.colorScheme
    CenteredNotice {
        Symbol(
            symbol = MiuixIcons.Symbol.Delete,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = colorScheme.error,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = message, color = colorScheme.error)
        if (onRetry != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = onRetry) { Text("重试") }
        }
    }
}

/**
 * 应用网格的加载中态：进度圈，可选说明文字。
 *
 * @param label 说明文字；为 null 时只显示进度圈。
 */
@Composable
fun AppsLoadingState(label: String? = null) {
    val colorScheme = MiuixTheme.colorScheme
    CenteredNotice {
        CircularProgressIndicator()
        if (label != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = label, color = colorScheme.onSurfaceSecondary)
        }
    }
}

/**
 * 应用网格的空态：apk 图标 + 说明。
 *
 * @param message 说明文字。
 */
@Composable
fun AppsEmptyState(message: String) {
    val colorScheme = MiuixTheme.colorScheme
    CenteredNotice {
        FileTypeIcon(type = FileTypeResolver.APK, iconSize = 48.dp)
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = message, color = colorScheme.onSurfaceSecondary)
    }
}

/** 应用网格的列布局参数：本机与远端两个列表共用。 */
val AppsGridContentPadding = PaddingValues(4.dp)

/** 应用网格的横向间距。 */
val AppsGridHorizontalSpacing = 8.dp

/** 应用网格的纵向间距。 */
val AppsGridVerticalSpacing = 12.dp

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
fun AppsGrid(
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
    contentPadding: PaddingValues = AppsGridContentPadding,
    content: LazyGridScope.() -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 80.dp),
        modifier = modifier,
        state = state,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(AppsGridHorizontalSpacing),
        verticalArrangement = Arrangement.spacedBy(AppsGridVerticalSpacing),
        content = content,
    )
}
