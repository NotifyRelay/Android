package github.xzynine.superislandui.floating.bigisland.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import github.xzynine.superislandui.common.AutoFitText
import github.xzynine.superislandui.common.AutoScrollText
import github.xzynine.superislandui.currentTimeMillis
import github.xzynine.superislandui.floating.common.IslandMetrics
import github.xzynine.superislandui.floating.common.rememberSuperIslandImagePainter
import github.xzynine.superislandui.model.components.ActionInfo
import github.xzynine.superislandui.model.components.MediaSessionData
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.time.Duration.Companion.milliseconds

/** 封面边长：模板建议不小于 224px，卡内按 72dp 显示。 */
private const val COVER_SIZE = 72

/**
 * 媒体大岛。
 *
 * @param mediaSession 会话数据
 * @param showControls 是否显示控制区
 * @param actions 载荷自带的按钮；非空时取代内置的上/播放暂停/下三键
 * @param picMap 图片键值表
 * @param onPlayPause 播放/暂停回调
 * @param onPrevious 上一首回调
 * @param onNext 下一首回调
 * @param progressNowMs 外部帧时钟；为空时自建秒级时钟
 */
@Composable
fun MediaIslandCompose(
    mediaSession: MediaSessionData,
    showControls: Boolean = true,
    actions: List<ActionInfo>? = null,
    picMap: Map<String, String>? = null,
    onPlayPause: () -> Unit = {},
    onPrevious: () -> Unit = {},
    onNext: () -> Unit = {},
    progressNowMs: Long? = null,
) {
    ExpandedMediaIsland(
        mediaSession = mediaSession,
        progressNowMs = progressNowMs,
        showControls = showControls,
        actions = actions,
        picMap = picMap,
        onPlayPause = onPlayPause,
        onPrevious = onPrevious,
        onNext = onNext,
    )
}

@Composable
private fun ExpandedMediaIsland(
    mediaSession: MediaSessionData,
    progressNowMs: Long?,
    showControls: Boolean,
    actions: List<ActionInfo>?,
    picMap: Map<String, String>?,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            val painter =
                rememberSuperIslandImagePainter(
                    url = mediaSession.coverUrl,
                )

            // 封面图片：有图显示图，无图显示默认音符占位
            Box(
                modifier =
                    Modifier
                        .size(COVER_SIZE.dp)
                        .clip(RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (painter != null) {
                    androidx.compose.foundation.Image(
                        painter = painter,
                        contentDescription = "歌曲封面",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(8.dp))
                                .padding(16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "\u266A",
                            fontSize = IslandMetrics.TITLE_FONT * 1.6f,
                            color = Color(0xFF888888.toInt()),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(IslandMetrics.BASE_UNIT * 0.125f))

            Column(
                modifier = Modifier.weight(1f),
            ) {
                AutoScrollText(
                    text = mediaSession.title.ifBlank { "未知" },
                    style = MiuixTheme.textStyles.title2.copy(fontWeight = FontWeight.Medium),
                    color = Color(0xFFFFFFFF.toInt()),
                    baseSpeedPxPerSec = 150f,
                    pauseMillis = 0,
                )

                Spacer(modifier = Modifier.height(IslandMetrics.BASE_UNIT * 0.042f))

                AutoFitText(
                    text = mediaSession.text.ifBlank { "未知" },
                    style = MiuixTheme.textStyles.body2,
                    color = Color(0xFFDDDDDD.toInt()),
                    minTextSize = 10f,
                )

                Spacer(modifier = Modifier.height(IslandMetrics.BASE_UNIT * 0.042f))

                Text(
                    text = "来自: ${mediaSession.deviceName}",
                    style = MiuixTheme.textStyles.body2,
                    color = Color(0xFFDDDDDD.toInt()),
                    fontSize = IslandMetrics.CAPTION_FONT,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // 进度条与时间：仅有进度信息时显示，位于正文与操作按钮之间
        val progressNow = rememberMediaProgressClock(mediaSession, progressNowMs)
        val progressFraction = mediaSession.progressFractionAt(progressNow)
        if (progressFraction != null) {
            Spacer(modifier = Modifier.height(IslandMetrics.BASE_UNIT * 0.104f))
            MediaProgressRow(
                fraction = progressFraction,
                positionMs = mediaSession.positionAt(progressNow) ?: 0L,
                durationMs = mediaSession.durationMs ?: 0L,
            )
        }

        // 载荷自带按钮时不受 showControls 影响：那些按钮是通知内容的一部分
        val hasPayloadActions = !actions.isNullOrEmpty()
        if (!showControls && !hasPayloadActions) return@Column

        // 控件行与卡片底边之间留出余量：按钮压到圆角上会被裁掉一角
        Spacer(modifier = Modifier.height(IslandMetrics.BASE_UNIT * 0.167f))

        if (hasPayloadActions) {
            // 载荷给了按钮就按载荷渲染，不再叠加内置控制键；ActionCompose 自身贴右
            ActionCompose(actions, picMap)
        } else {
            // 三个控制键等分可用宽度，高度与字号随分到的宽度推导，不写死尺寸
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val buttonSize =
                    ((maxWidth - CONTROL_GAP * 2) / 3).coerceAtMost(CONTROL_MAX_SIZE)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(CONTROL_GAP, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ControlButton(label = "上一首", size = buttonSize, onClick = onPrevious)
                    ControlButton(
                        label = if (mediaSession.isPlaying) "暂停" else "播放",
                        size = buttonSize,
                        onClick = onPlayPause,
                        emphasized = true,
                    )
                    ControlButton(label = "下一首", size = buttonSize, onClick = onNext)
                }
            }
        }
    }
}

/**
 * 控制按钮：主操作（播放/暂停）用强调底色，其余用中性底色。
 *
 * 形状由内容决定：只有文字时为圆角矩形胶囊（圆角取高度一半，两端半圆但整体不是正圆）；
 * 圆形按钮的圆就是图标本身，故这里不画正圆。
 *
 * @param label 按钮文案
 * @param onClick 点击回调
 * @param emphasized 是否为强调（主）操作
 */
@Composable
private fun ControlButton(
    label: String,
    size: Dp,
    onClick: () -> Unit,
    emphasized: Boolean = false,
) {
    Box(
        modifier =
            Modifier
                .height(size)
                .clip(RoundedCornerShape(size / 2))
                .background(if (emphasized) CONTROL_PRIMARY else CONTROL_NEUTRAL)
                .clickable { onClick() }
                .padding(horizontal = size * CONTROL_PADDING_RATIO),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = (size.value * CONTROL_TEXT_RATIO).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 控制键等分宽度后的尺寸上限。 */
private val CONTROL_MAX_SIZE = 44.dp

/** 控制键之间的间距。 */
private val CONTROL_GAP = 8.dp

/** 控制键字号相对高度的比例。 */
private const val CONTROL_TEXT_RATIO = 0.36f

/** 控制键左右内边距相对高度的比例。 */
private const val CONTROL_PADDING_RATIO = 0.45f

/** 主操作按钮底色。 */
private val CONTROL_PRIMARY = Color(0xFF3A3A3C)

/** 次操作按钮底色。 */
private val CONTROL_NEUTRAL = Color(0xFF2C2C2E)

/**
 * 播放进度的时间基准。
 *
 * [progressNowMs] 非空时直接采用（供已有帧时钟的宿主复用，进度随帧平滑推进）；
 * 为空时自建秒级时钟，只在播放中且带采样时刻时前移，暂停与未标注采样时刻停在原处。
 * 口径与超级岛计时器组件一致：进度由本地时钟推算，对端无需按进度推送。
 *
 * 记忆键取采样相关的标量而非整个会话：会话对象常由宿主逐帧重建，
 * 键在对象上会让状态与计时协程每帧重启，进度在采样值与当前时刻之间反复跳动。
 *
 * @param mediaSession 媒体会话。
 * @param progressNowMs 外部时钟；为空时自建。
 * @returns 用于推算进度的当前时刻（epoch 毫秒）。
 */
@Composable
private fun rememberMediaProgressClock(
    mediaSession: MediaSessionData,
    progressNowMs: Long?,
): Long {
    // 外部已在逐帧推进：不再自建秒表，避免两套时钟各写一次状态
    if (progressNowMs != null) return progressNowMs
    val advancing = mediaSession.isPlaying && mediaSession.sampledAtMs > 0L && mediaSession.durationMs != null
    val nowState =
        remember(mediaSession.sampledAtMs, mediaSession.positionMs, mediaSession.isPlaying) {
            mutableLongStateOf(mediaSession.sampledAtMs.takeIf { it > 0L } ?: currentTimeMillis())
        }
    LaunchedEffect(mediaSession.sampledAtMs, mediaSession.positionMs, mediaSession.isPlaying, advancing) {
        if (!advancing) return@LaunchedEffect
        while (true) {
            nowState.longValue = currentTimeMillis()
            delay(1_000L.milliseconds)
        }
    }
    return nowState.longValue
}

/**
 * 播放进度：一条细进度条加两端时间。
 *
 * 进度比例与位置由调用方按当前时刻推算后传入，本组件只负责绘制，
 * 因此暂停时进度停在原处、不自行推进。
 */
@Composable
private fun MediaProgressRow(
    fraction: Float,
    positionMs: Long,
    durationMs: Long,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(PROGRESS_TRACK_HEIGHT)
                    .clip(RoundedCornerShape(PROGRESS_TRACK_HEIGHT / 2))
                    .background(Color(0x33FFFFFF)),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth(fraction.coerceIn(0f, 1f))
                        .fillMaxSize()
                        .clip(RoundedCornerShape(PROGRESS_TRACK_HEIGHT / 2))
                        .background(PROGRESS_COLOR),
            )
        }
        Spacer(modifier = Modifier.height(IslandMetrics.BASE_UNIT * 0.042f))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatDuration(positionMs),
                style = MiuixTheme.textStyles.body2,
                color = Color(0xB3FFFFFF),
                fontSize = 11.sp,
            )
            Text(
                text = formatDuration(durationMs),
                style = MiuixTheme.textStyles.body2,
                color = Color(0xB3FFFFFF),
                fontSize = 11.sp,
            )
        }
    }
}

/** 毫秒格式化为 `m:ss` 或 `h:mm:ss`；非正数返回 `0:00`。 */
internal fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        hours.toString() + ":" + minutes.toString().padStart(2, '0') + ":" + seconds.toString().padStart(2, '0')
    } else {
        minutes.toString() + ":" + seconds.toString().padStart(2, '0')
    }
}

/** 进度条高度：与展开态卡片细进度条同一档。 */
private val PROGRESS_TRACK_HEIGHT = 3.dp

/**
 * 已播进度颜色。
 *
 * 媒体载荷没有携带进度色的字段，取系统主色蓝作为默认，与按钮底色同色系。
 */
private val PROGRESS_COLOR = Color(0xFF3482FF)
