package com.xzyht.notifyrelay.superislandui.ui.island.common

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.xzyht.notifyrelay.superislandui.island.model.core.BgInfo
import com.xzyht.notifyrelay.superislandui.island.model.core.ParamV2
import com.xzyht.notifyrelay.superislandui.ui.island.big.SuperIslandTemplateCompose
import com.xzyht.notifyrelay.superislandui.ui.island.small.BigIslandCollapsedCompose
import com.xzyht.notifyrelay.superislandui.ui.island.small.collapsedCapsuleColor
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.util.lerp as lerpFloat

/** 展开时长：形态展开比收起需要更多时间。 */
private const val EXPAND_DURATION_MS = 460

/** 收起时长。 */
private const val COLLAPSE_DURATION_MS = 320

/** 展开始终先快后慢。 */
private val expandSpec = tween<Float>(durationMillis = EXPAND_DURATION_MS, easing = FastOutSlowInEasing)

/** 收起同样先快后慢，时长略短。 */
private val collapseSpec = tween<Float>(durationMillis = COLLAPSE_DURATION_MS, easing = FastOutSlowInEasing)

/** 默认展开态圆角。 */
private val DEFAULT_EXPANDED_CORNER_RADIUS = 16.dp

/** 折叠态圆角：大于任意胶囊高度，由形状裁切出端部半圆。 */
private val COLLAPSED_CORNER_RADIUS = 999.dp

/**
 * 内容内缩比例（相对圆角半径）。
 *
 * 圆角为 R 时，内接于角落 1/4 圆的内容矩形最大内缩为 R(1 − 1/√2) ≈ 0.293R，
 * 超过这个量内容就会压进圆弧被裁掉。展开态内容按此内缩。
 */
const val CONTENT_INSET_RATIO = 0.293f

/** 描边宽度。 */
private val BORDER_WIDTH = 1.dp

/** 描边颜色。 */
private val BORDER_COLOR = Color(0x80FFFFFF)

/** bgInfo.type=2 时背景图占卡片宽度的比例。 */
private const val BACKGROUND_RIGHT_WIDTH_FRACTION = 0.45f

/** 形变外框阴影高度。 */
private val MORPH_SHADOW_ELEVATION = 6.dp

/** 收起态进度环的默认颜色（绿）。 */
private val DEFAULT_PROGRESS_COLOR = Color(0xFF34C759)

/** 收起态进度环线宽。 */
private val PROGRESS_STROKE_WIDTH = 2.dp

/**
 * 展开态与收起态之间的形态变换容器。
 *
 * 两态内容只被测量、不被切换组合：外框宽高由同一条形态变换进度同时插值到两态实测尺寸，
 * 宽度随高度一同收缩；圆角、背景色与描边由同一进度驱动，折叠时圆角增大到胶囊圆角、
 * 背景色从展开态颜色与透明度渐变到折叠态颜色与透明度。
 * 两态内容都以顶部中心为锚点放置，高度收缩时顶部边缘不动。
 *
 * 两个方向都按先快后慢的缓动推进，展开时长长于收起。
 *
 * 给出 [collapsedProgress] 时，收起态的白色描边让位给沿胶囊轮廓的进度环：环自左侧圆弧
 * 下端起沿左侧圆弧向上、经顶边向右、再沿右侧圆弧向下绕行一周，按进度比例填充；
 * 描边与进度环由同一收起进度交替显隐，形态变换期间不出现两套轮廓同时可见。
 *
 * 调用方负责把解析与回调提到本容器之外：两态内容始终参与测量，lambda 内重建状态会每帧重算。
 * 两态内容须关闭自身背景、圆角与描边，否则会出现两套外形叠加。
 *
 * @param expanded 目标态；变化时触发一次形变
 * @param expandedBackgroundColor 展开态背景色（含透明度），进度为 0 时生效
 * @param collapsedBackgroundColor 折叠态背景色（含透明度），进度为 1 时生效
 * @param modifier 施加于外框
 * @param expandedCornerRadius 展开态圆角；折叠过程中由该值逐步增大到胶囊圆角
 * @param backgroundPic 展开态背景图在 pics 中的键；为空时不绘制背景图
 * @param backgroundPicMap 背景图键值表
 * @param backgroundPicRightSide 背景图只铺右侧（bgInfo.type=2）
 * @param showBorder 是否绘制白色描边；厂商岛卡片无描边，媒体卡需要
 * @param showShadow 是否绘制外框阴影；厂商岛卡片无阴影
 * @param collapsedProgress 收起态进度 0~1；null 表示不画进度环，仍用白色描边
 * @param progressColor 进度环颜色
 * @param expandedContent 展开态内容
 * @param collapsedContent 收起态内容
 */
@Composable
fun SuperIslandExpandableCard(
    expanded: Boolean,
    expandedBackgroundColor: Color,
    collapsedBackgroundColor: Color,
    modifier: Modifier = Modifier,
    expandedCornerRadius: Dp = DEFAULT_EXPANDED_CORNER_RADIUS,
    backgroundPic: String? = null,
    backgroundPicMap: Map<String, String>? = null,
    backgroundPicRightSide: Boolean = false,
    showBorder: Boolean = true,
    showShadow: Boolean = true,
    collapsedProgress: Float? = null,
    progressColor: Color = DEFAULT_PROGRESS_COLOR,
    expandedContent: @Composable () -> Unit,
    collapsedContent: @Composable () -> Unit,
) {
    // 形态变换进度：0 为完全展开，1 为完全收起
    val collapseProgress by animateFloatAsState(
        targetValue = if (expanded) 0f else 1f,
        animationSpec = if (expanded) expandSpec else collapseSpec,
        label = "SuperIslandExpandableCard-progress",
    )

    val shape = RoundedCornerShape(lerp(expandedCornerRadius, COLLAPSED_CORNER_RADIUS, collapseProgress))
    val surfaceColor = lerpColor(expandedBackgroundColor, collapsedBackgroundColor, collapseProgress)
    // 有进度环时，白色描边随收起进度淡出，把轮廓让给绿色进度环
    val borderAlpha =
        if (!showBorder) {
            0f
        } else if (collapsedProgress == null) {
            BORDER_COLOR.alpha * collapseProgress
        } else {
            BORDER_COLOR.alpha * collapseProgress * (1f - collapseProgress)
        }

    // 外框尺寸由两态内容的实测尺寸决定，不随父约束撑满
    Box(modifier = modifier) {
        // 表面层负责底色、描边与内容裁切；进度环不放在这一层内，否则会被裁掉半条线宽
        Box(
            modifier =
                Modifier
                    .then(if (showShadow) Modifier.shadow(elevation = MORPH_SHADOW_ELEVATION, shape = shape) else Modifier)
                    .clip(shape)
                    .background(color = surfaceColor, shape = shape)
                    .border(
                        width = BORDER_WIDTH,
                        color = BORDER_COLOR.copy(alpha = borderAlpha),
                        shape = shape,
                    ),
        ) {
            // 背景图铺在内容之下：随收起进度淡出，形状由外层裁切
            if (backgroundPic != null) {
                val painter =
                    rememberSuperIslandImagePainter(
                        url = null,
                        picMap = backgroundPicMap,
                        iconKey = backgroundPic,
                    )
                if (painter != null) {
                    val fade = Modifier.graphicsLayer { alpha = 1f - collapseProgress }
                    if (backgroundPicRightSide) {
                        Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) {
                            Image(
                                painter = painter,
                                contentDescription = null,
                                modifier = fade.fillMaxWidth(BACKGROUND_RIGHT_WIDTH_FRACTION).fillMaxHeight(),
                                contentScale = ContentScale.Crop,
                            )
                        }
                    } else {
                        Image(
                            painter = painter,
                            contentDescription = null,
                            modifier = fade.matchParentSize(),
                            contentScale = ContentScale.Crop,
                        )
                    }
                }
            }

            // 留白只包展开态：收起态内容是定高胶囊端部元素，不该被内缩。
            // 两态各自测量后尺寸插值，展开态那份含留白、收起态那份不含，动画高度仍单调。
            MorphContent(
                expanded = expanded,
                progress = collapseProgress,
                expandedContent = {
                    Box(modifier = Modifier.padding(expandedCornerRadius * CONTENT_INSET_RATIO)) {
                        expandedContent()
                    }
                },
                collapsedContent = collapsedContent,
            )
        }

        if (collapsedProgress != null) {
            Canvas(Modifier.matchParentSize()) {
                drawCapsuleProgress(
                    fraction = collapsedProgress,
                    alpha = collapseProgress,
                    color = progressColor,
                    strokeWidth = PROGRESS_STROKE_WIDTH.toPx(),
                )
            }
        }
    }
}

/**
 * 沿胶囊轮廓绘制进度环。
 *
 * 起点是左侧圆弧下端与底边的交点，绕行方向为「左侧圆弧向上 → 顶边向右 → 右侧圆弧向下 →
 * 底边向左」。路径按线宽内缩半个线宽，避免描边被画布边缘裁掉一半。
 *
 * @param fraction 进度比例 0~1
 * @param alpha 整体透明度；形态未收起时为 0
 * @param color 环颜色
 * @param strokeWidth 线宽（像素）
 */
private fun DrawScope.drawCapsuleProgress(
    fraction: Float,
    alpha: Float,
    color: Color,
    strokeWidth: Float,
) {
    if (alpha <= 0f || fraction <= 0f) return

    val inset = strokeWidth / 2f
    val left = inset
    val top = inset
    val right = size.width - inset
    val bottom = size.height - inset
    val height = bottom - top
    val radius = height / 2f
    val width = right - left
    // 宽度不足两端半圆时无法构成胶囊，放弃绘制
    if (width <= height || radius <= 0f) return

    val path =
        Path().apply {
            // 左侧圆弧下端
            moveTo(left + radius, bottom)
            // 左侧圆弧：自正下方经最左点转到正上方；角度递增即顺时针，须经过 180° 而非 0°
            arcTo(
                rect = Rect(left, top, left + 2f * radius, bottom),
                startAngleDegrees = 90f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false,
            )
            // 顶边向右
            lineTo(right - radius, top)
            // 右侧圆弧：自正上方经最右点转回正下方
            arcTo(
                rect = Rect(right - 2f * radius, top, right, bottom),
                startAngleDegrees = 270f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false,
            )
            close()
        }

    val measure = PathMeasure().apply { setPath(path, false) }
    val total = measure.length
    if (total <= 0f) return

    val segment = Path()
    measure.getSegment(0f, total * fraction.coerceIn(0f, 1f), segment, true)
    drawPath(
        path = segment,
        color = color.copy(alpha = alpha),
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
    )
}

/**
 * 按形态变换进度布局两态内容。
 *
 * 宽度与高度取两态实测尺寸在同一进度下的插值，因此两者同步收缩而非各自独立过渡。
 * 两态内容同时叠放并以互补透明度交接；底色由外框按同一进度渐变。
 * 目标态始终绘制在顶层，淡出的旧态位于其下，不遮挡目标态的点击。
 *
 * @param expanded 目标态；决定两态的叠放次序
 */
@Composable
private fun MorphContent(
    expanded: Boolean,
    progress: Float,
    expandedContent: @Composable () -> Unit,
    collapsedContent: @Composable () -> Unit,
) {
    SubcomposeLayout { constraints ->
        // 两态都按宽松约束测量：折叠态宽度随内容收缩，展开态自行填满可用宽度
        val loose = constraints.copy(minWidth = 0, minHeight = 0)

        val expandedPlaceable =
            subcompose(MorphSlot.Expanded) {
                Box(Modifier.graphicsLayer { alpha = 1f - progress }) { expandedContent() }
            }.first().measure(loose)

        val collapsedPlaceable =
            subcompose(MorphSlot.Collapsed) {
                Box(Modifier.graphicsLayer { alpha = progress }) { collapsedContent() }
            }.first().measure(loose)

        val width = lerpFloat(expandedPlaceable.width.toFloat(), collapsedPlaceable.width.toFloat(), progress).roundToInt()
        val height = lerpFloat(expandedPlaceable.height.toFloat(), collapsedPlaceable.height.toFloat(), progress).roundToInt()

        layout(width, height) {
            // 顶部中心锚定：两态都贴顶居中，高度收缩时顶部边缘保持不动
            val expandedX = (width - expandedPlaceable.width) / 2
            val collapsedX = (width - collapsedPlaceable.width) / 2
            if (expanded) {
                collapsedPlaceable.place(collapsedX, 0)
                expandedPlaceable.place(expandedX, 0)
            } else {
                expandedPlaceable.place(expandedX, 0)
                collapsedPlaceable.place(collapsedX, 0)
            }
        }
    }
}

/** 形态变换的两态内容槽位。 */
private enum class MorphSlot {
    Expanded,
    Collapsed,
}

/**
 * 超级岛卡片宿主：统一形变容器、底色解析、模板总装与摘要胶囊的装配。
 *
 * 两端只注入各自的状态来源、交互与回调；[expandedContent] 与 [collapsedContent] 为空时
 * 使用默认的 [SuperIslandTemplateCompose] 与 [BigIslandCollapsedCompose] 装配。
 *
 * @param expanded 目标展开态。
 * @param isOverlapping 是否处于重叠提示态。
 * @param paramV2 解析后的模板载荷。
 * @param picMap 图片键值表。
 * @param bgInfo 背景信息。
 * @param modifier 外框修饰符。
 * @param expandedContent 自定义展开态内容；null 时使用默认模板总装。
 * @param collapsedContent 自定义收起态内容；null 时使用默认摘要胶囊。
 */
@Composable
fun SuperIslandCardHost(
    expanded: Boolean,
    isOverlapping: Boolean,
    paramV2: ParamV2?,
    picMap: Map<String, String>?,
    bgInfo: BgInfo?,
    modifier: Modifier = Modifier,
    expandedContent: (@Composable () -> Unit)? = null,
    collapsedContent: (@Composable () -> Unit)? = null,
) {
    val expandedBackground = parseIslandColor(bgInfo?.colorBg) ?: superIslandCardColor(isOverlapping)
    val collapsedBackground = collapsedCapsuleColor(isOverlapping)
    SuperIslandExpandableCard(
        expanded = expanded,
        expandedBackgroundColor = expandedBackground,
        collapsedBackgroundColor = collapsedBackground,
        modifier = modifier,
        expandedCornerRadius = SUPER_ISLAND_CARD_CORNER_RADIUS,
        backgroundPic = bgInfo?.picBg,
        backgroundPicMap = picMap,
        backgroundPicRightSide = bgInfo?.type == 2,
        showBorder = false,
        showShadow = false,
        expandedContent =
            expandedContent ?: {
                SuperIslandTemplateCompose(
                    paramV2 = paramV2,
                    picMap = picMap,
                    drawSurface = false,
                )
            },
        collapsedContent =
            collapsedContent ?: {
                BigIslandCollapsedCompose(
                    bigIsland = null,
                    picMap = picMap,
                    drawSurface = false,
                )
            },
    )
}
