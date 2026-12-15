package com.xzyht.notifyrelay.shared.ui.pages.history

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.base.util.time.TimestampFormatter
import com.xzyht.notifyrelay.domain.feature.notification.history.NotificationHistoryEntry
import com.xzyht.notifyrelay.shared.feature.appslist.viewmodel.remoteFilterViewModel
import com.xzyht.notifyrelay.shared.feature.notification.viewmodel.RemoteFilterViewModel
import com.xzyht.notifyrelay.shared.ui.common.filetype.FileTypeIcon
import com.xzyht.notifyrelay.shared.ui.common.filetype.FileTypeResolver
import com.xzyht.notifyrelay.superislandui.island.render.AutoScrollText
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/** 提示去抖：避免连续点击重复弹出同一条提示。 */
internal object ToastDebounce {
    var lastToastTime: Long = 0L
    const val DEBOUNCE_MILLIS: Long = 1500L
}

@Composable
fun NotificationCard(
    record: NotificationHistoryEntry,
    appIcon: ImageBitmap?,
    actionPort: NotificationActionPort,
    getCachedAppInfo: (String?) -> Pair<String, ImageBitmap?>,
    cardColor: Color,
    contentColor: Color,
    installedPackages: Set<String>,
    /**
     * 可选长按回调（默认 `null`，即不注册长按，历史页行为与改动前逐字一致）。
     *
     * 通知字段转储页用它触发「复制该通知的完整字段」或「下载该通知的 JSON」；
     * [enableClick] 为 `false` 时点击不执行「启动应用」，仅保留长按。
     */
    onLongClick: (() -> Unit)? = null,
    /** 是否启用点击启动对应应用；转储页传 `false` 以免误触跳转。 */
    enableClick: Boolean = true,
    /** 是否在卡片上额外外显原始包名（默认 `false`，历史页不显示，行为不变）。 */
    showPackageName: Boolean = false,
    /**
     * 记录原包名映射后的本机等价包名。
     *
     * 列表在构造分组时已经映射过一次，传入结果可让每张卡片省去一次映射与一次滤镜端口查找；
     * 传 null 时卡片自行映射（独立使用本组件的调用方）。
     */
    mappedPackageName: String? = null,
    /** 映射后包名的图标；调用方已按包名缓存时直接传入。 */
    mappedAppIcon: ImageBitmap? = null,
    viewModel: RemoteFilterViewModel? = null,
    /**
     * 卡片占用的固定总高度（含外层上下留白）。
     *
     * 多列网格里单条通知卡片传入与折叠分组卡片相同的高度；未指定时按内容自适应。
     */
    fixedHeight: Dp? = null,
    /** 历史列表传 true：标题只在卡片悬停或聚焦时滚动，其余调用处始终滚动。 */
    scrollOnFocus: Boolean = false,
) {
    val notificationTextStyles = MiuixTheme.textStyles
    val cardColorScheme = MiuixTheme.colorScheme
    val scrollActivation = rememberHistoryCardScrollActivation()
    val titleScrollEnabled = !scrollOnFocus || scrollActivation.active

    // 映射结果与图标都可由调用方给出；未给出时才回落到组件内自取
    val mappedPkg =
        mappedPackageName
            ?: (viewModel ?: remoteFilterViewModel()).mapToLocalPackage(record.packageName, installedPackages)
    val cachedIcon = mappedAppIcon ?: getCachedAppInfo(mappedPkg).second
    val displayAppIcon = cachedIcon ?: appIcon

    // 修正：单条通知卡片标题应为原始通知标题
    val displayTitle = record.title ?: "(无标题)"

    // 点击启动对应应用；[enableClick] 为 false（转储页）时不注册点击，避免误触跳转。
    // 逻辑与改动前逐字一致，仅改为按需挂载。
    val handleClick: (() -> Unit)? =
        if (!enableClick) {
            null
        } else {
            {
                // 跳转到对应应用主界面
                val pkg = record.packageName
                if (pkg.isNotEmpty()) {
                    val failure = actionPort.openApp(mappedPkg)
                    if (failure != null) {
                        val now = System.currentTimeMillis()
                        if (now - ToastDebounce.lastToastTime > ToastDebounce.DEBOUNCE_MILLIS) {
                            actionPort.showToast(failure)
                            ToastDebounce.lastToastTime = now
                        }
                    } else {
                        // 仅在即将跳转前显示通知标题和内容
                        val title = record.title ?: "(无标题)"
                        val text = record.text ?: "(无内容)"
                        actionPort.resendAsHighPriority(title, text)
                    }
                }
            }
        }

    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .then(if (fixedHeight != null) Modifier.height(fixedHeight) else Modifier)
                .padding(vertical = 4.dp)
                .then(if (scrollOnFocus) scrollActivation.modifier else Modifier),
        onClick = handleClick,
        onLongPress = onLongClick,
        cornerRadius = 8.dp,
        insideMargin = PaddingValues(12.dp),
        colors =
            CardDefaults.defaultColors(
                color = cardColor,
                contentColor = contentColor,
            ),
        showIndication = true,
        pressFeedbackType = PressFeedbackType.Tilt,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (displayAppIcon != null) {
                Image(
                    bitmap = displayAppIcon,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                )
            } else {
                FileTypeIcon(type = FileTypeResolver.APK, iconSize = 32.dp)
            }
            Spacer(modifier = Modifier.width(8.dp))
            // 标题单行滚动，长标题不撑高单条通知卡片
            Box(modifier = Modifier.weight(1f)) {
                AutoScrollText(
                    text = displayTitle,
                    style = notificationTextStyles.body2,
                    color = cardColorScheme.onSurface,
                    enabled = titleScrollEnabled,
                )
            }
        }
        if (showPackageName) {
            // 转储页需要直接看到原始包名（未经等价映射），便于与通知结构比对
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = record.packageName,
                style = notificationTextStyles.body2.copy(color = cardColorScheme.primary),
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = record.text ?: "(无内容)",
            style = notificationTextStyles.body1.copy(color = cardColorScheme.onSurface),
            maxLines = if (fixedHeight != null) 2 else Int.MAX_VALUE,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text =
                TimestampFormatter.format(record.time),
            style = notificationTextStyles.body2.copy(color = cardColorScheme.onSurfaceSecondary),
            maxLines = 1,
        )
    }
}
