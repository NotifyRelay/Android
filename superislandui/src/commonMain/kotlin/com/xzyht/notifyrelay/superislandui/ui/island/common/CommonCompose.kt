package com.xzyht.notifyrelay.superislandui.ui.island.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xzyht.notifyrelay.base.util.image.SuperIslandImageUtils
import com.xzyht.notifyrelay.base.util.text.ColorUtils
import com.xzyht.notifyrelay.base.util.time.TimerClock
import com.xzyht.notifyrelay.base.util.time.nowMillis
import com.xzyht.notifyrelay.superislandui.island.model.component.TimerInfo
import com.xzyht.notifyrelay.superislandui.island.model.formatDuration
import com.xzyht.notifyrelay.superislandui.island.render.LocalSuperIslandReceivedAtMs
import com.xzyht.notifyrelay.superislandui.island.render.MarqueeText
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text
import kotlin.time.Duration.Companion.milliseconds

/**
 * 通用图片加载组件
 * 用于A区和B区的图片渲染
 */
@Composable
fun CommonImageCompose(
    picKey: String?,
    picMap: Map<String, String>?,
    size: Dp = 18.dp,
    isFocusIcon: Boolean = false,
    contentDescription: String? = null,
) {
    // 对于焦点图标，即使picKey为空，也尝试从picMap中获取
    if (!isFocusIcon && picKey.isNullOrBlank()) return

    // 获取当前主题
    val isDarkTheme = isSystemInDarkTheme()

    val iconUrl =
        if (isFocusIcon) {
            resolveFocusIconUrl(picMap, picKey, isDarkTheme)
        } else {
            resolveIconUrl(picMap, picKey)
        }

    // 预览模式下：只有在有有效URL时才显示占位符
    if (LocalInspectionMode.current) {
        if (iconUrl.isNullOrBlank()) return
        Box(
            modifier =
                Modifier
                    .size(size)
                    .background(Color.Gray.copy(alpha = 0.3f), CircleShape),
        )
        return
    }

    val painter = rememberSuperIslandImagePainter(iconUrl, picMap)

    if (painter != null) {
        Image(
            painter = painter,
            contentDescription = contentDescription,
            modifier = Modifier.size(size),
        )
    }
}

/**
 * 通用占位图片组件
 * 用于需要占位但不实际加载图片的场景
 */
@Composable
fun CommonImagePlaceholder(
    show: Boolean,
    size: Dp = 18.dp,
) {
    if (show) {
        Spacer(modifier = Modifier.size(size))
    }
}

/** 定宽大字的宽度折算：按 3 个数字的字宽估计。 */
private const val FIXED_WIDTH_DIGITS = 3

/** 单个数字字符的宽度折算（相对字号），含字间距。 */
private const val DIGIT_WIDTH_RATIO = 0.62f

/**
 * 摘要态文本行：大字与小字在同一行横向排列。
 *
 * 大岛 A/B 区的模板结构图里，「正文大字」与前置/后置小字共处一行，
 * 不是上下两行，故摘要态不能用 [CommonTextBlockCompose] 的纵向文本块。
 *
 * @param frontTitle 前置小字，位于大字之前
 * @param title 大字
 * @param content 后置小字，位于大字之后
 * @param titleFontSize 大字字号
 * @param smallFontSize 小字号
 * @param titleColor 大字颜色
 * @param smallColor 小字颜色
 * @param monospace 是否使用等宽字体（等宽数字组件）
 * @param fixedWidthTitle 大字按定宽显示：宽度固定为 3 个数字，超长压成省略号
 */
@Composable
fun SummaryTextRow(
    frontTitle: String? = null,
    title: String? = null,
    content: String? = null,
    titleFontSize: TextUnit = 15.sp,
    smallFontSize: TextUnit = 12.sp,
    titleColor: Color = Color.White,
    smallColor: Color = Color(0x99FFFFFF),
    monospace: Boolean = false,
    fixedWidthTitle: Boolean = false,
) {
    val family = if (monospace) FontFamily.Monospace else FontFamily.Default
    Row(verticalAlignment = Alignment.CenterVertically) {
        frontTitle?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                color = smallColor,
                fontSize = smallFontSize,
                fontFamily = family,
                maxLines = 1,
            )
        }
        title?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                color = titleColor,
                fontSize = titleFontSize,
                fontFamily = family,
                maxLines = 1,
                // 定宽大字：模板要求超长压缩显示为「...」
                overflow = if (fixedWidthTitle) TextOverflow.Ellipsis else TextOverflow.Clip,
                modifier =
                    if (fixedWidthTitle) {
                        // 定宽上限容得下 3 个数字加一个省略号：模板规定最多显示 3 位数字
                        Modifier.widthIn(max = (titleFontSize.value * DIGIT_WIDTH_RATIO * (FIXED_WIDTH_DIGITS + 1)).dp)
                    } else {
                        Modifier
                    },
            )
        }
        content?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                color = smallColor,
                fontSize = smallFontSize,
                fontFamily = family,
                maxLines = 1,
                modifier = Modifier.padding(start = 2.dp),
            )
        }
    }
}

/**
 * 通用文本块的Compose实现
 * 用于A区和B区的文本渲染
 */
@Composable
fun CommonTextBlockCompose(
    frontTitle: String?,
    title: String?,
    content: String?,
    narrow: Boolean,
    highlight: Boolean,
    monospace: Boolean,
    horizontalPadding: Dp = 6.dp,
    frontTitleColor: Color = Color(0xCCFFFFFF),
    frontTitleFontSize: TextUnit = 11.sp,
    highlightColor: Color? = null,
    titleColor: Color = if (highlight) (highlightColor ?: Color(0xFF40C4FF)) else Color.White,
    titleFontSize: TextUnit = 14.sp,
    contentColor: Color = Color(0xCCFFFFFF),
    contentFontSize: TextUnit = 12.sp,
    maxWidth: Dp = 160.dp, // 文本块宽度上限：短文本按内容宽，超宽进入滚动
) {
    // 确定字体家族
    val fontFamily =
        when {
            monospace -> FontFamily.Monospace
            narrow -> FontFamily.SansSerif
            else -> FontFamily.Default
        }

    Column(
        modifier =
            Modifier
                // 上限内自适应：短文本按内容宽，超宽文本进入 MarqueeText 滚动
                .widthIn(max = maxWidth)
                .padding(start = horizontalPadding),
    ) {
        // 前置标题
        frontTitle?.let {
            MarqueeText(
                text = it,
                style =
                    TextStyle(
                        fontFamily = fontFamily,
                        fontSize = frontTitleFontSize,
                    ),
                color = frontTitleColor,
                baseSpeedPxPerSec = 80f,
                pauseMillis = 800,
            )
        }

        // 主标题
        title?.let {
            MarqueeText(
                text = it,
                style =
                    TextStyle(
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                        fontSize = titleFontSize,
                    ),
                color = titleColor,
                baseSpeedPxPerSec = 100f,
                pauseMillis = 1000,
            )
        }

        // 内容
        content?.let {
            MarqueeText(
                text = it,
                style =
                    TextStyle(
                        fontFamily = fontFamily,
                        fontSize = contentFontSize,
                    ),
                color = contentColor,
                baseSpeedPxPerSec = 130f, // 基础滚动速度，单位：px/秒
                pauseMillis = 200,
            )
        }
    }
}

/**
 * 圆形进度环。
 *
 * [isCCW] 取模板对 `progressInfo.isCCW` 的定义：false 从 3 点钟方向起画，true 从 12 点钟方向起画；
 * 两种取值都顺时针推进。为支持该起点，这里直接画弧而不是用 Miuix 的进度指示器。
 *
 * @param progress 进度 0-100
 * @param colorReach 已完成部分颜色
 * @param colorUnReach 未完成部分颜色
 * @param strokeWidth 线宽
 * @param size 直径
 * @param isCCW true 表示起点在 12 点钟方向
 */
@Composable
fun CircularProgressCompose(
    progress: Int,
    colorReach: Color,
    colorUnReach: Color,
    strokeWidth: Dp,
    size: Dp = 20.dp,
    isCCW: Boolean = false,
) {
    val fraction = progress.coerceIn(0, 100).toFloat() / 100f
    Canvas(modifier = Modifier.size(size)) {
        val stroke = strokeWidth.toPx()
        // 环外缘与控件边界重合：Stroke 沿路径中线两侧各占半个线宽，
        // 因此路径半径取「尺寸一半减半个线宽」，视觉上环才是占满控件的整圈。
        val radius = this.size.minDimension / 2f - stroke / 2f
        // Compose 的 0 度指向 3 点钟方向，顺时针为正角
        val startAngle = if (isCCW) 270f else 0f
        drawCircle(
            color = colorUnReach,
            radius = radius,
            center = center,
            style = Stroke(width = stroke),
        )
        // 圆弧必须显式给出与圆同一外接矩形：不指定时 drawArc 按整个画布尺寸画，
        // 半径会比圆大一个线宽，弧与槽不同心，看起来就是「进度环没对齐」。
        val arcSize = radius * 2f
        drawArc(
            color = colorReach,
            startAngle = startAngle,
            sweepAngle = 360f * fraction,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(arcSize, arcSize),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}

/**
 * 解析厂商颜色（`#RRGGBB` / `#AARRGGBB`）；空白或非法输入返回 null，调用方沿用默认色。
 */
fun parseIslandColor(value: String?): Color? {
    val text = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    // 协议两种写法都存在：带 # 的 ColorUtils.parseColor，不带 # 的 ColorUtils.parseColorOr
    val argb = ColorUtils.parseColor(text) ?: ColorUtils.parseColorOr(text, 0).takeIf { it != 0 }
    return argb?.let { Color(it) }
}

/**
 * 安全解析不带 `#` 前缀的十六进制颜色文本；空白或非法输入返回 [default]。
 */
fun parseColorSafe(
    s: String?,
    default: Int,
): Int = s?.let { ColorUtils.parseColor(it) } ?: ColorUtils.parseColorOr(s, default)

/**
 * 格式化计时器信息。
 *
 * 基准经 [TimerClock.rebase] 换算到本地时钟：计时器来自其他设备时，两个时间戳取对端
 * 时钟，直接与本地当前时刻相减会把两端时钟偏差算进显示值。
 *
 * @param timer 计时器信息
 * @param localSampleMs 收到该计时器时的本地时刻；默认沿用 [TimerInfo.timerSystemCurrent]，
 *   即视作与本地同一时钟。远端计时器应由调用方传入实际接收时刻。
 */
fun formatTimerInfo(
    timer: TimerInfo,
    localSampleMs: Long = timer.timerSystemCurrent,
): String {
    val now = nowMillis()
    val timerType = timer.timerType
    val base = TimerClock.rebase(timerType, timer.timerWhen, timer.timerSystemCurrent, localSampleMs)
    // 正计时：开始时刻；倒计时：结束时刻。两种口径的时间戳都在本地换算后使用
    val timerWhen = base?.whenMs ?: timer.timerWhen
    val timerSystemCurrent = base?.currentMs ?: timer.timerSystemCurrent

    val displayValue: Long =
        when (timerType) {
            -2 -> { // 倒计时暂停
                // 暂停状态：剩余时间 = 结束时间 - 状态变更时间
                val remaining = timerWhen - timerSystemCurrent
                remaining.coerceAtLeast(0)
            }
            -1 -> { // 倒计时进行中
                // 进行中状态：剩余时间 = 结束时间 - 当前时间
                val remaining = timerWhen - now
                remaining.coerceAtLeast(0)
            }
            2 -> { // 正计时暂停
                // 暂停状态：已过时间 = 状态变更时间 - 开始时间
                val elapsed = timerSystemCurrent - timerWhen
                elapsed.coerceAtLeast(0)
            }
            1 -> { // 正计时进行中
                // 进行中状态：已过时间 = 当前时间 - 开始时间
                val elapsed = now - timerWhen
                elapsed.coerceAtLeast(0)
            }
            else -> 0
        }

    return formatDuration(displayValue)
}

/**
 * 超级岛根布局组件。
 *
 * 展开态内容四周留出 [ISLAND_EXPANDED_PADDING]：横向取「躲开圆角圆弧所需的内缩量」，
 * 纵向取常规行距。收起态不套这层留白——胶囊两端本就是圆角，A/B 区内容就该落在端部。
 *
 * @param content 卡片内容
 * @param isOverlapping 是否处于重叠提示态
 * @param drawSurface 是否自行绘制卡片表面；由外部形变容器统一绘制时传 false
 * @param expanded 当前是否为展开态；收起态不加留白
 */
@Composable
fun SuperIslandComposeRoot(
    content: @Composable () -> Unit,
    isOverlapping: Boolean = false,
    drawSurface: Boolean = true,
    expanded: Boolean = true,
) {
    // 自绘表面时由本组件给留白；交给形变容器绘制时留白也归它，避免双重内缩
    val padding = if (drawSurface) ISLAND_EXPANDED_PADDING else PaddingValues(0.dp)
    if (drawSurface) {
        Card(
            cornerRadius = SUPER_ISLAND_CARD_CORNER_RADIUS,
            colors = CardDefaults.defaultColors(color = superIslandCardColor(isOverlapping)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(padding)) {
                content()
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

/** 展开态卡片圆角：厂商卡片取高度的约三分之一。 */
val SUPER_ISLAND_CARD_CORNER_RADIUS = 36.dp

/** 展开态内容四周留白：四边均取 0.293R。 */
private val ISLAND_EXPANDED_PADDING =
    PaddingValues(SUPER_ISLAND_CARD_CORNER_RADIUS * CONTENT_INSET_RATIO)

/**
 * 超级岛卡片的表面色：重叠提示态为红色，常态为半透明黑。
 *
 * 形态变换容器以本函数返回值作唯一背景色，保证展开与收起共用同一底色。
 * 用半透明黑而不是实色灰：厂商卡片在浅色桌面上显示为 #383838，正是黑色以约 0.76
 * 的透明度叠加浅色背景的结果，换深色壁纸时底色也随之变化。
 */
fun superIslandCardColor(isOverlapping: Boolean): Color =
    if (isOverlapping) {
        Color(0xCCB3261E)
    } else {
        Color(0xCC000000)
    }

/**
 * 计时器文本随时间刷新。
 *
 * 仅计时进行中（正计时 `timerType=1` / 倒计时 `timerType=-1`）每秒重算，暂停与无效类型保持首次格式化的结果。
 * 计时基准按 [LocalSuperIslandReceivedAtMs] 换算到本地时钟，远端内容的时钟偏差因此不进入显示值。
 *
 * @param timerInfo 计时器信息。
 * @returns 随时间更新的格式化文本。
 */
@Composable
fun rememberTimerText(timerInfo: TimerInfo): String {
    val receivedAtMs = LocalSuperIslandReceivedAtMs.current
    val displayState =
        remember(timerInfo, receivedAtMs) {
            mutableStateOf(formatTimerInfo(timerInfo, receivedAtMs ?: timerInfo.timerSystemCurrent))
        }
    val isTimerRunning = timerInfo.timerType == 1 || timerInfo.timerType == -1
    LaunchedEffect(timerInfo, receivedAtMs) {
        if (!isTimerRunning) return@LaunchedEffect
        while (true) {
            displayState.value = formatTimerInfo(timerInfo, receivedAtMs ?: timerInfo.timerSystemCurrent)
            delay(1000.milliseconds)
        }
    }
    return displayState.value
}

/** 大岛模板的统一单行文本：解析简单 HTML 后按给定配色与字号渲染。 */
@Composable
fun IslandText(
    text: String,
    color: Color,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight? = null,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    Text(
        text = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString(text),
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        maxLines = maxLines,
        overflow = overflow,
        modifier = modifier,
    )
}

/**
 * 大岛模板的统一图标：按 url 加载位图并裁圆角；url 为空或解码失败时不渲染。
 *
 * @param url 图片地址；为空时不渲染。
 * @param size 图标边长。
 * @param corner 圆角半径。
 * @param modifier 施加于图标的修饰符。
 */
@Composable
fun IslandIcon(
    url: String?,
    size: Dp,
    corner: Dp,
    modifier: Modifier = Modifier,
) {
    if (url.isNullOrEmpty()) return
    rememberSuperIslandImagePainter(url)?.let { painter ->
        Image(
            painter = painter,
            contentDescription = null,
            modifier = modifier.size(size).clip(RoundedCornerShape(corner)),
        )
    }
}

/**
 * 大岛模板的图文行：图标在左、文本在右，图标缺失时文本不缩进。
 *
 * @param iconKey 图片键；由调用方经 [resolveIconUrl] 解析后的 url 传入。
 * @param text 右侧文本。
 * @param color 文本颜色。
 * @param iconSize 图标边长。
 * @param iconCorner 图标圆角。
 * @param textFontSize 文本字号。
 * @param picMap 图片键值表；为空时不渲染图标。
 * @param modifier 施加于行的修饰符。
 */
@Composable
fun IslandImageTextRow(
    iconKey: String?,
    text: String,
    color: Color,
    iconSize: Dp,
    iconCorner: Dp,
    textFontSize: TextUnit,
    picMap: Map<String, String>?,
    modifier: Modifier = Modifier,
) {
    val url = iconKey?.let { resolveIconUrl(picMap, it) }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        IslandIcon(url = url, size = iconSize, corner = iconCorner)
        if (!url.isNullOrEmpty()) Spacer(modifier = Modifier.width(IslandGap.Inline))
        IslandText(text = text, color = color, fontSize = textFontSize)
    }
}
