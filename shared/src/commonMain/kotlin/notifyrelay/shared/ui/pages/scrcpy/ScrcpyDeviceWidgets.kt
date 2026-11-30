package notifyrelay.shared.ui.pages.scrcpy

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import notifyrelay.domain.feature.device.model.DeviceInfo
import notifyrelay.shared.ui.common.SectionSmallTitle
import notifyrelay.shared.ui.common.UiSpacing
import notifyrelay.shared.ui.common.rememberAppHaptics
import notifyrelay.shared.ui.port.ScrcpySessionSnapshot
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.MoreCircle
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/**
 * 设备条目：名称、地址与连接动作。
 *
 * @param device 设备信息
 * @param connected 该设备是否已连上 adb
 * @param actionText 动作按钮文案
 * @param actionEnabled 动作是否可用
 * @param actionInProgress 动作进行中
 * @param onContentClick 点击条目主体
 * @param onAction 点击动作按钮
 * @param onLongClick 长按条目
 */
@Composable
fun ScrcpyDeviceTile(
    device: DeviceInfo,
    connected: Boolean,
    actionText: String,
    actionEnabled: Boolean,
    actionInProgress: Boolean,
    onContentClick: () -> Unit,
    onAction: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val haptics = rememberAppHaptics()
    Card(
        colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainer),
        pressFeedbackType = PressFeedbackType.Sink,
        onClick = haptics.contextClick,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .combinedClickable(onClick = onContentClick, onLongClick = onLongClick)
                    .padding(UiSpacing.PageItem),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(end = UiSpacing.CardContent),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(
                    Modifier
                        .size(8.dp)
                        .background(
                            color = if (connected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.outline,
                            shape = CircleShape,
                        ),
                )
                Spacer(Modifier.width(UiSpacing.PageItem))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        device.displayName,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Text(
                        device.ip,
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (actionInProgress) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(UiSpacing.Medium))
                }
                TextButton(text = actionText, onClick = onAction, enabled = actionEnabled && !actionInProgress)
            }
        }
    }
}

/**
 * 会话状态卡：投屏中、ADB 已连接、未连接三态。
 *
 * @param statusLine 已连接目标地址；空串时不展示
 * @param adbConnected adb 是否已连接
 * @param snapshot 会话快照；非空表示正在投屏
 * @param connectedDeviceLabel 已连接设备的型号；空串时不展示
 * @param selectedDevice 选中的设备
 */
@Composable
fun ScrcpyStatusCard(
    statusLine: String,
    adbConnected: Boolean,
    snapshot: ScrcpySessionSnapshot?,
    connectedDeviceLabel: String,
    selectedDevice: DeviceInfo?,
) {
    when {
        snapshot != null -> {
            Card(colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.primaryContainer)) {
                Column(modifier = Modifier.fillMaxWidth().padding(UiSpacing.CardContent)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(MiuixIcons.MoreCircle, contentDescription = null, tint = MiuixTheme.colorScheme.primary)
                        Spacer(Modifier.width(UiSpacing.Medium))
                        Text(
                            "投屏中",
                            fontWeight = FontWeight.SemiBold,
                            color = MiuixTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Text(snapshot.deviceName, fontSize = 13.sp, color = MiuixTheme.colorScheme.onPrimaryContainer)
                    Text(
                        snapshot.width.toString() + "×" + snapshot.height + " · " + snapshot.codecLabel.ifBlank { "未知" },
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }

        adbConnected -> {
            val container = MiuixTheme.colorScheme.tertiaryContainer
            val content = MiuixTheme.colorScheme.onTertiaryContainer
            Card(colors = CardDefaults.defaultColors(color = container)) {
                Column(modifier = Modifier.fillMaxWidth().padding(UiSpacing.CardContent)) {
                    Text(
                        "ADB 已连接",
                        fontWeight = FontWeight.SemiBold,
                        color = content,
                    )
                    if (statusLine.isNotBlank()) {
                        Text(statusLine, fontSize = 13.sp, color = content)
                    }
                    if (connectedDeviceLabel.isNotBlank()) {
                        Text(
                            "设备：" + connectedDeviceLabel,
                            fontSize = 13.sp,
                            color = content,
                        )
                    }
                }
            }
        }

        else -> {
            Card(colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.fillMaxWidth().padding(UiSpacing.CardContent)) {
                    Text(
                        "ADB 未连接",
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Text(
                        selectedDevice?.ip ?: "未选择设备",
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}

/**
 * 日志面板：只读展示最近的会话事件。
 *
 * @param lines 事件文本，按时间倒序
 */
@Composable
fun ScrcpyLogsPanel(lines: List<String>) {
    SectionSmallTitle("日志", showLeadingSpacer = false)
    Card {
        Column(modifier = Modifier.fillMaxWidth().padding(UiSpacing.CardContent)) {
            lines.forEach { line ->
                Text(line, fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
        }
    }
}

/** 卡片内的分区标签。 */
@Composable
fun ScrcpyCardLabel(text: String) {
    Text(
        text = text,
        modifier =
            Modifier
                .padding(horizontal = UiSpacing.CardTitle)
                .padding(top = UiSpacing.CardContent, bottom = UiSpacing.FieldLabelBottom),
        fontWeight = FontWeight.Medium,
    )
}

/** 卡片内一行说明文本。 */
@Composable
fun ScrcpyCardHint(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = UiSpacing.CardTitle, vertical = UiSpacing.CardContent),
        fontSize = 13.sp,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
}

/** 两列等宽按钮行。 */
@Composable
fun ScrcpyButtonRow(
    leftText: String,
    leftEnabled: Boolean,
    onLeft: () -> Unit,
    rightText: String,
    rightEnabled: Boolean,
    onRight: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = UiSpacing.CardContent, vertical = UiSpacing.CardContent),
        horizontalArrangement = Arrangement.spacedBy(UiSpacing.Medium),
    ) {
        TextButton(text = leftText, onClick = onLeft, enabled = leftEnabled, modifier = Modifier.weight(1f))
        TextButton(text = rightText, onClick = onRight, enabled = rightEnabled, modifier = Modifier.weight(1f))
    }
}
