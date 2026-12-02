package notifyrelay.shared.ui.pages.superisland

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import notifyrelay.domain.feature.notification.history.SuperIslandHistoryEntry
import notifyrelay.shared.ui.port.LocalImageDecodePort
import notifyrelay.shared.ui.viewmodel.AppIconViewModel
import notifyrelay.shared.ui.viewmodel.appIconViewModel
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

const val SUPER_ISLAND_IMAGE_MAX_DIMENSION = 320

@Composable
fun SuperIslandHistoryImage(
    imageKey: String,
    data: String,
    modifier: Modifier = Modifier,
    viewModel: AppIconViewModel = appIconViewModel(),
) {
    val colorScheme = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles

    val imagePort = LocalImageDecodePort.current ?: error("LocalImageDecodePort 未提供")

    val imageBitmap by produceState(initialValue = imagePort.cached(data), key1 = data) {
        val cached = imagePort.cached(data)
        if (cached != null) {
            value = cached
            return@produceState
        }
        val loaded = imagePort.decode(data)
        if (loaded != null) imagePort.putCache(data, loaded)
        value = loaded
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val shown = imageBitmap
        if (shown != null) {
            Image(
                bitmap = shown,
                contentDescription = imageKey,
                modifier =
                    Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                text = data.take(120),
                style = textStyles.body2,
                color = colorScheme.onSurfaceVariantSummary,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(colorScheme.surfaceVariant)
                        .padding(8.dp),
            )
        }
        if (imageKey.isNotBlank()) {
            Text(
                text = imageKey,
                style = textStyles.body2,
                color = colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun rememberAppIconBitmap(packageName: String?): ImageBitmap? {
    val target = remember(packageName) { packageName?.takeIf { it.isNotBlank() } }
    val viewModel: AppIconViewModel = appIconViewModel()
    val iconUpdateKey by viewModel.iconUpdatesFlow.collectAsState()
    val bitmapState =
        produceState<ImageBitmap?>(initialValue = null, key1 = target, key2 = iconUpdateKey) {
            if (target == null) {
                value = null
                return@produceState
            }
            val cached = viewModel.externalIcon(target) { value = it }
            if (value != null) return@produceState
            viewModel.iconWithAutoRequest(target) { value = it }
        }
    return bitmapState.value
}

/**
 * 历史条目的应用图标。
 *
 * 优先使用岛数据自带的 `miui.focus.pic_app_icon`（发送端提供的图标最贴近真实来源），
 * 缺失或尚未解码时按包名取本机图标缓存。
 *
 * 岛内图标要解码才有位图，首帧只能先给包名图标；解码完成后自动换成岛内图标。
 * 直接返回空会让头部在展开前一直显示占位，视觉上像「展开后才加载」。
 *
 * @param entry 该行对应的历史条目；为空表示只按包名取图标。
 * @param packageName 包名，用于回落。
 * @param packageIcons 包名到「应用名 + 图标」的缓存。
 * @returns 图标位图；两者都不可得时为 null，由 [SuperIslandAppIcon] 画占位。
 */
@Composable
fun SuperIslandHistoryIcon(
    entry: SuperIslandHistoryEntry?,
    packageName: String?,
    packageIcons: Map<String, Pair<String, ImageBitmap?>>,
): ImageBitmap? {
    val fallback = packageName?.takeIf { it.isNotBlank() }?.let { packageIcons[it]?.second }
    val embedded = appIconDataOf(entry) ?: return fallback
    val port = LocalImageDecodePort.current ?: return fallback
    val state =
        produceState(initialValue = port.cached(embedded), key1 = embedded) {
            if (value != null) return@produceState
            val decoded = port.decode(embedded)
            if (decoded != null) port.putCache(embedded, decoded)
            value = decoded
        }
    return state.value ?: fallback
}

@Composable
fun SuperIslandAppIcon(
    iconBitmap: ImageBitmap?,
    iconPackage: String?,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles
    if (iconBitmap != null) {
        Image(
            bitmap = iconBitmap,
            contentDescription = iconPackage,
            modifier =
                modifier
                    .size(size)
                    .clip(RoundedCornerShape(12.dp)),
            contentScale = ContentScale.Crop,
        )
    } else {
        val fallback =
            remember(iconPackage) {
                iconPackage
                    ?.substringAfterLast('.')
                    ?.takeLast(2)
                    ?.uppercase()
                    ?: "APP"
            }
        Box(
            modifier =
                modifier
                    .size(size)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = fallback,
                style = textStyles.footnote1,
                color = colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
        }
    }
}
