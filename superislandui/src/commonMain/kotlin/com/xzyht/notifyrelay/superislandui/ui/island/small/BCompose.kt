package com.xzyht.notifyrelay.superislandui.ui.island.small

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.base.util.text.DataUrlUtils
import com.xzyht.notifyrelay.superislandui.island.parse.BComponent
import com.xzyht.notifyrelay.superislandui.island.parse.BEmpty
import com.xzyht.notifyrelay.superislandui.island.parse.BFixedWidthDigitInfo
import com.xzyht.notifyrelay.superislandui.island.parse.BImageText2
import com.xzyht.notifyrelay.superislandui.island.parse.BImageText3
import com.xzyht.notifyrelay.superislandui.island.parse.BImageText4
import com.xzyht.notifyrelay.superislandui.island.parse.BImageText6
import com.xzyht.notifyrelay.superislandui.island.parse.BPicInfo
import com.xzyht.notifyrelay.superislandui.island.parse.BProgressTextInfo
import com.xzyht.notifyrelay.superislandui.island.parse.BSameWidthDigitInfo
import com.xzyht.notifyrelay.superislandui.island.parse.BTextInfo
import com.xzyht.notifyrelay.superislandui.island.render.LocalSuperIslandReceivedAtMs
import com.xzyht.notifyrelay.superislandui.ui.island.common.CircularProgressCompose
import com.xzyht.notifyrelay.superislandui.ui.island.common.CommonImageCompose
import com.xzyht.notifyrelay.superislandui.ui.island.common.CommonImagePlaceholder
import com.xzyht.notifyrelay.superislandui.ui.island.common.SummaryTextRow
import com.xzyht.notifyrelay.superislandui.ui.island.common.formatTimerInfo
import com.xzyht.notifyrelay.superislandui.ui.island.common.parseColorSafe
import com.xzyht.notifyrelay.superislandui.ui.island.common.rememberSuperIslandImagePainter
import com.xzyht.notifyrelay.superislandui.ui.island.common.resolveIconUrl
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/**
 * B区组件的Compose实现
 */
@Composable
fun BCompose(
    bComp: BComponent,
    picMap: Map<String, String>?,
    highlightColor: Color? = null,
) {
    Row(
        modifier = Modifier.wrapContentWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (bComp) {
            is BImageText2 -> {
                // 图标
                CommonImageCompose(
                    picKey = bComp.picKey,
                    picMap = picMap,
                    size = 20.dp,
                    isFocusIcon = false,
                    contentDescription = null,
                )

                // 文本内容：摘要态大字与小字同行
                SummaryTextRow(
                    frontTitle = bComp.frontTitle,
                    title = bComp.title,
                    content = bComp.content,
                    titleColor = if (bComp.showHighlightColor) (highlightColor ?: Color(0xFF40C4FF)) else Color.White,
                )
            }

            is BImageText3 -> {
                // 图标
                CommonImageCompose(
                    picKey = bComp.picKey,
                    picMap = picMap,
                    size = 20.dp,
                    isFocusIcon = false,
                    contentDescription = null,
                )

                // 文本内容：图文组件3 只有大字
                SummaryTextRow(
                    title = bComp.title,
                    titleColor = if (bComp.showHighlightColor) (highlightColor ?: Color(0xFF40C4FF)) else Color.White,
                )
            }

            is BImageText4 -> {
                // 图标 - 仅创建占位，不实际加载图片
                CommonImagePlaceholder(
                    show = !bComp.pic.isNullOrBlank(),
                    size = 20.dp,
                )

                // 文本内容：大字与小字同行
                SummaryTextRow(
                    title = bComp.title,
                    content = bComp.content,
                )
            }
            is BImageText6 -> {
                // 图标 - 只加载data URL格式的图片
                val iconUrl = resolveIconUrl(picMap, bComp.picKey)
                // 只处理data URL格式的图片
                if (iconUrl?.let { DataUrlUtils.isDataUrl(it) } == true) {
                    val painter = rememberSuperIslandImagePainter(iconUrl, picMap, bComp.picKey)

                    if (painter != null) {
                        Image(
                            painter = painter,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // 文本内容（图文组件6：数字/大字，最多3个数字）
                SummaryTextRow(
                    title = bComp.title,
                    titleColor = if (bComp.showHighlightColor) (highlightColor ?: Color(0xFF40C4FF)) else Color.White,
                    // 模板：数字最多 3 个，超出压成省略号
                    fixedWidthTitle = true,
                )
            }

            is BTextInfo -> {
                // 文本内容：前置小字 + 大字 + 后置小字同行
                SummaryTextRow(
                    frontTitle = bComp.frontTitle,
                    title = bComp.title,
                    content = bComp.content,
                    titleColor = if (bComp.showHighlightColor) (highlightColor ?: Color(0xFF40C4FF)) else Color.White,
                )
            }

            is BFixedWidthDigitInfo -> {
                // 文本内容：定宽数字 + 后置小字，等宽显示
                SummaryTextRow(
                    title = bComp.digit,
                    content = bComp.content,
                    titleColor = if (bComp.showHighlightColor) (highlightColor ?: Color(0xFF40C4FF)) else Color.White,
                    monospace = true,
                )
            }

            is BSameWidthDigitInfo -> {
                // 处理计时信息或数字
                val timer = bComp.timer
                val isTimerRunning = timer != null && (timer.timerType == 1 || timer.timerType == -1)

                // 标题文本：优先使用 digit，否则格式化 timer（暂停时也直接显示格式化后的值）
                val titleText =
                    if (timer != null) {
                        // 基准按接收时刻换算到本地时钟，远端内容的时钟偏差不进入显示值
                        val receivedAtMs = LocalSuperIslandReceivedAtMs.current
                        val sampleMs = receivedAtMs ?: timer.timerSystemCurrent
                        // 使用 remember + key 确保 timer 变化时重置状态
                        var displayText by remember(timer, sampleMs) {
                            mutableStateOf(formatTimerInfo(timer, sampleMs))
                        }

                        // 仅计时进行中才每秒刷新
                        if (isTimerRunning) {
                            LaunchedEffect(timer, sampleMs) {
                                while (true) {
                                    displayText = formatTimerInfo(timer, sampleMs)
                                    delay(1000L.milliseconds)
                                }
                            }
                        }

                        displayText
                    } else {
                        bComp.digit ?: ""
                    }

                // 文本内容：等宽数字 + 后置小字
                SummaryTextRow(
                    title = titleText,
                    content = bComp.content,
                    titleColor = if (bComp.showHighlightColor) (highlightColor ?: Color(0xFF40C4FF)) else Color.White,
                    monospace = true,
                )
            }

            is BProgressTextInfo -> {
                // 进度环 + 图标
                val size = 20.dp
                Box(
                    modifier = Modifier.size(size),
                    contentAlignment = Alignment.Center, // 确保内部元素居中
                ) {
                    // 实现圆形进度环
                    CircularProgressCompose(
                        progress = bComp.progress,
                        colorReach = Color(parseColorSafe(bComp.colorReach, 0xFF3482FF.toInt())),
                        colorUnReach = Color(parseColorSafe(bComp.colorUnReach, 0x33333333)),
                        strokeWidth = 2.5.dp,
                        size = size,
                        // 模板：isCCW=false 从 3 点钟起画，true 从 12 点钟起画
                        isCCW = bComp.isCCW,
                    )

                    // 中心图标
                    bComp.picKey?.let { picKey ->
                        val iconUrl = resolveIconUrl(picMap, picKey)
                        val painter = rememberSuperIslandImagePainter(iconUrl, picMap, picKey)

                        if (painter != null) {
                            Image(
                                painter = painter,
                                contentDescription = null,
                                modifier =
                                    Modifier
                                        .size(size - 6.dp)
                                        .align(Alignment.Center),
                            )
                        }
                    }
                }

                // 文本内容：进度文本组件，进度环左侧或右侧的文本
                SummaryTextRow(
                    frontTitle = bComp.frontTitle,
                    title = bComp.title,
                    content = bComp.content,
                    titleColor = if (bComp.showHighlightColor) (highlightColor ?: Color(0xFF40C4FF)) else Color.White,
                )
            }

            is BPicInfo -> {
                // 图片组件
                CommonImageCompose(
                    picKey = bComp.picKey,
                    picMap = picMap,
                    size = 24.dp,
                    isFocusIcon = false,
                    contentDescription = null,
                )
            }

            is BEmpty -> {
                // 空组件，不显示任何内容
            }
        }
    }
}
