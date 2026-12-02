package github.xzynine.superislandui.floating.bigisland.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import github.xzynine.superislandui.common.AutoFitText
import github.xzynine.superislandui.common.AutoScrollText
import github.xzynine.superislandui.currentTimeMillis
import github.xzynine.superislandui.floating.common.rememberSuperIslandImagePainter
import github.xzynine.superislandui.model.components.MediaSessionData
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.time.Duration.Companion.milliseconds

private const val COVER_SIZE = 80

@Composable
fun MediaIslandCompose(
    mediaSession: MediaSessionData,
    isExpanded: Boolean = true,
    showControls: Boolean = true,
    onCollapse: () -> Unit = {},
    onPlayPause: () -> Unit = {},
    onPrevious: () -> Unit = {},
    onNext: () -> Unit = {},
    onClose: () -> Unit = {},
    progressNowMs: Long? = null,
) {
    ExpandedMediaIsland(
        mediaSession = mediaSession,
        progressNowMs = progressNowMs,
        showControls = showControls,
        onPlayPause = onPlayPause,
        onPrevious = onPrevious,
        onNext = onNext,
        onClose = onClose,
    )
}

@Composable
private fun ExpandedMediaIsland(
    mediaSession: MediaSessionData,
    progressNowMs: Long?,
    showControls: Boolean,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(8.dp),
    ) {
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
                            fontSize = 32.sp,
                            color = Color(0xFF888888.toInt()),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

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

                Spacer(modifier = Modifier.height(4.dp))

                AutoFitText(
                    text = mediaSession.text.ifBlank { "未知" },
                    style = MiuixTheme.textStyles.body2,
                    color = Color(0xFFDDDDDD.toInt()),
                    minTextSize = 10f,
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "来自: ${mediaSession.deviceName}",
                    style = MiuixTheme.textStyles.body2,
                    color = Color(0xFFDDDDDD.toInt()),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // 进度条与时间：仅有进度信息时显示，位于正文与操作按钮之间
        val progressNow = rememberMediaProgressClock(mediaSession, progressNowMs)
        val progressFraction = mediaSession.progressFractionAt(progressNow)
        if (progressFraction != null) {
            Spacer(modifier = Modifier.height(10.dp))
            MediaProgressRow(
                fraction = progressFraction,
                positionMs = mediaSession.positionAt(progressNow) ?: 0L,
                durationMs = mediaSession.durationMs ?: 0L,
            )
        }

        if (!showControls) return@Column

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .clickable { onPrevious() }
                        .padding(8.dp),
            ) {
                Text(
                    text = "上一首",
                    style = MiuixTheme.textStyles.body2,
                    color = Color(0xFFFFFFFF.toInt()),
                )
            }

            Box(
                modifier =
                    Modifier
                        .clickable { onPlayPause() }
                        .padding(8.dp),
            ) {
                Text(
                    text = if (mediaSession.isPlaying) "暂停" else "播放",
                    style = MiuixTheme.textStyles.body2,
                    color = Color(0xFFFFFFFF.toInt()),
                )
            }

            Box(
                modifier =
                    Modifier
                        .clickable { onNext() }
                        .padding(8.dp),
            ) {
                Text(
                    text = "下一首",
                    style = MiuixTheme.textStyles.body2,
                    color = Color(0xFFFFFFFF.toInt()),
                )
            }
        }
    }
}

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
        Spacer(modifier = Modifier.height(4.dp))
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

/** 进度条高度。 */
private val PROGRESS_TRACK_HEIGHT = 3.dp

/** 已播进度颜色。 */
private val PROGRESS_COLOR = Color(0xFF40C4FF)
