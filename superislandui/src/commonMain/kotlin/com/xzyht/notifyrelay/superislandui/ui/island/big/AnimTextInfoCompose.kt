package com.xzyht.notifyrelay.superislandui.ui.island.big

import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.base.util.image.SuperIslandImageUtils
import com.xzyht.notifyrelay.base.util.text.ColorUtils
import com.xzyht.notifyrelay.superislandui.island.model.component.AnimTextInfo
import com.xzyht.notifyrelay.superislandui.island.render.LocalSuperIslandReceivedAtMs
import com.xzyht.notifyrelay.superislandui.ui.island.common.IslandMetrics
import com.xzyht.notifyrelay.superislandui.ui.island.common.formatTimerInfo
import com.xzyht.notifyrelay.superislandui.ui.island.common.rememberSuperIslandImagePainter
import com.xzyht.notifyrelay.superislandui.ui.island.common.resolveIconUrl
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Text
import kotlin.time.Duration.Companion.milliseconds

/**
 * 动画文本信息Compose组件
 */
@Composable
fun AnimTextInfoCompose(
    animTextInfo: AnimTextInfo,
    picMap: Map<String, String>? = null,
) {
    val preferDark = isSystemInDarkTheme()

    Row {
        // 左侧图标：模板要求图标与文本整体纵向居中
        val iconSize = 60.dp
        var finalIconUrl: String?

        // 复用图标选择和解析逻辑
        val iconKey =
            if (preferDark) {
                (
                    animTextInfo.icon.srcDark
                        ?: animTextInfo.icon.src
                )
            } else {
                animTextInfo.icon.src
            }

        // 1. 优先尝试直接用图标 key 加载，使用统一的URL解析工具
        finalIconUrl = resolveIconUrl(picMap, iconKey)

        // 2. 如果失败，尝试 picMap 中以 "miui.focus.pic_" 开头的第二个 key
        if (finalIconUrl.isNullOrEmpty() && picMap != null) {
            finalIconUrl = SuperIslandImageUtils.resolveFallbackIconUrl(picMap)
        }

        // 显示图标，使用统一的图片加载工具
        if (!finalIconUrl.isNullOrEmpty()) {
            val painter = rememberSuperIslandImagePainter(finalIconUrl)
            painter?.let {
                Image(
                    painter = it,
                    contentDescription = null,
                    modifier = Modifier.size(iconSize),
                )
            }
        }

        // 右侧文本区
        val textColumnModifier =
            if (!finalIconUrl.isNullOrEmpty()) {
                Modifier.padding(start = 8.dp).weight(1f)
            } else {
                Modifier.weight(1f)
            }

        Column(modifier = textColumnModifier) {
            // 等价逻辑：
            // major = title ?: formattedTimer；若 major 是时间串则用等宽字体；
            // secondary = content ?: (title!=null && formattedTimer!=null ? formattedTimer : null)

            val hasTimer = animTextInfo.timerInfo != null
            // 基准按接收时刻换算到本地时钟，远端内容的时钟偏差不进入显示值
            val receivedAtMs = LocalSuperIslandReceivedAtMs.current
            val timerSampleMs = receivedAtMs ?: animTextInfo.timerInfo?.timerSystemCurrent
            val timerState =
                remember(animTextInfo.timerInfo, timerSampleMs) {
                    mutableStateOf(
                        animTextInfo.timerInfo?.let { formatTimerInfo(it, timerSampleMs ?: it.timerSystemCurrent) },
                    )
                }
            if (hasTimer) {
                // 仅计时进行中（正计时 timerType=1 / 倒计时 timerType=-1）才每秒刷新，暂停/无效类型静态显示
                val isTimerRunning = animTextInfo.timerInfo.timerType == 1 || animTextInfo.timerInfo.timerType == -1
                LaunchedEffect(animTextInfo.timerInfo, timerSampleMs) {
                    if (!isTimerRunning) return@LaunchedEffect
                    while (true) {
                        timerState.value = formatTimerInfo(animTextInfo.timerInfo, timerSampleMs ?: animTextInfo.timerInfo.timerSystemCurrent)
                        delay(1000.milliseconds)
                    }
                }
            }

            val majorText = animTextInfo.title ?: timerState.value
            val majorColor =
                when {
                    preferDark -> ColorUtils.parseColor(animTextInfo.colorTitleDark)
                    else -> ColorUtils.parseColor(animTextInfo.colorTitle)
                } ?: 0xFFFFFFFF.toInt()
            majorText?.let { text ->
                val isTimeLike = text.matches(Regex("[0-9: ]{2,}"))
                Text(
                    text = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString(text),
                    fontSize = IslandMetrics.TITLE_FONT,
                    fontWeight = FontWeight.Light,
                    color = Color(majorColor),
                    maxLines = 1,
                    fontFamily = if (isTimeLike) FontFamily.Monospace else null,
                )
            }

            val secondaryText =
                animTextInfo.content ?: run {
                    if (!animTextInfo.title.isNullOrBlank() && timerState.value != null) timerState.value else null
                }
            val secondaryColor =
                when {
                    preferDark -> ColorUtils.parseColor(animTextInfo.colorContentDark)
                    else -> ColorUtils.parseColor(animTextInfo.colorContent)
                } ?: 0xFFDDDDDD.toInt()
            secondaryText?.let { text ->
                Text(
                    text = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString(text),
                    fontSize = IslandMetrics.BODY_FONT,
                    color = Color(secondaryColor),
                    maxLines = 1,
                )
            }
        }
    }
}
