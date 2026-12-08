package com.xzyht.notifyrelay.shared.ui.guide

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.time.Duration.Companion.milliseconds

/** 引导页应用 Logo 的平台实现在启动时提供。 */
val LocalGuideAppLogo = staticCompositionLocalOf<(@Composable (Modifier) -> Unit)?> { null }

@Composable
fun GuideGlowBackground(modifier: Modifier = Modifier) {
    val colorScheme = MiuixTheme.colorScheme
    val infiniteTransition = rememberInfiniteTransition(label = "guideGlow")
    val drift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 7200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "guideGlowDrift",
    )
    val secondaryDrift by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.85f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 9600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "guideGlowSecondaryDrift",
    )

    Canvas(modifier = modifier) {
        val radius = size.minDimension * 0.95f
        val firstCenter =
            Offset(
                x = size.width * (0.15f + 0.70f * drift),
                y = size.height * (0.10f + 0.28f * (1f - drift)),
            )
        val secondCenter =
            Offset(
                x = size.width * (0.10f + 0.80f * secondaryDrift),
                y = size.height * (0.58f + 0.32f * drift),
            )

        drawCircle(
            brush =
                Brush.radialGradient(
                    colors =
                        listOf(
                            colorScheme.primary.copy(alpha = 0.22f),
                            Color.Transparent,
                        ),
                    center = firstCenter,
                    radius = radius,
                ),
            radius = radius,
            center = firstCenter,
        )
        drawCircle(
            brush =
                Brush.radialGradient(
                    colors =
                        listOf(
                            colorScheme.secondary.copy(alpha = 0.16f),
                            Color.Transparent,
                        ),
                    center = secondCenter,
                    radius = radius * 0.72f,
                ),
            radius = radius * 0.72f,
            center = secondCenter,
        )
    }
}

@Composable
fun GuidePageHeader(
    stepLabel: String,
    title: String,
    subtitle: String,
) {
    val colorScheme = MiuixTheme.colorScheme
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Text(
            text = stepLabel,
            style = MiuixTheme.textStyles.footnote1,
            color = colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = title,
            style = MiuixTheme.textStyles.title2,
            color = colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MiuixTheme.textStyles.body2,
            color = colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
fun GuidePermissionItem(
    title: String,
    summary: String,
    granted: Boolean,
    onClick: () -> Unit,
    grantedText: String = "已授权",
    pendingText: String = "去开启",
    extraContent: @Composable () -> Unit = {},
) {
    val colorScheme = MiuixTheme.colorScheme
    BasicComponent(
        title = title,
        summary = summary,
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        startAction = {
            Box(
                modifier =
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (granted) colorScheme.primary else colorScheme.outline),
            )
        },
        endActions = {
            Text(
                text = if (granted) grantedText else pendingText,
                style = MiuixTheme.textStyles.body2,
                color = if (granted) colorScheme.primary else colorScheme.error,
            )
        },
        bottomAction = extraContent,
        onClick = onClick,
    )
    HorizontalDivider(color = colorScheme.dividerLine, thickness = 1.dp)
}

@Composable
fun GuideSectionLabel(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MiuixTheme.colorScheme
    Column(modifier = modifier.padding(top = 16.dp, bottom = 10.dp)) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.title3,
            color = colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = description,
            style = MiuixTheme.textStyles.body2,
            color = colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
fun GuidePageFooter(
    hint: String?,
    nextText: String,
    nextEnabled: Boolean,
    onBack: () -> Unit,
    onNext: () -> Unit,
    hintColor: Color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        if (hint != null) {
            Text(
                text = hint,
                style = MiuixTheme.textStyles.footnote1,
                color = hintColor,
                textAlign = TextAlign.Center,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                text = "上一步",
                onClick = onBack,
                modifier = Modifier.defaultMinSize(minWidth = 88.dp, minHeight = 50.dp),
                minWidth = 88.dp,
                minHeight = 50.dp,
            )
            Button(
                onClick = onNext,
                enabled = nextEnabled,
                modifier =
                    Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 50.dp),
                minWidth = 0.dp,
                minHeight = 50.dp,
            ) {
                Text(
                    text = nextText,
                    style = MiuixTheme.textStyles.button,
                )
            }
        }
    }
}

/**
 * 权限清单小节：分节标题加一张承载若干权限项的卡片。
 *
 * 可选权限页与必要权限页都是这个外壳，只有小节文案与条目内容不同；
 * 卡片宽度与条目容器属于外壳自身的排版契约，由本组件持有。
 *
 * @param title 小节标题。
 * @param description 小节说明。
 * @param content 权限项，通常是一组 [GuidePermissionItem]。
 */
@Composable
fun GuidePermissionSection(
    title: String,
    description: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    GuideSectionLabel(title = title, description = description)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(content = content)
    }
}

/**
 * 引导页顶部品牌块：应用 Logo、主标题与副标题。
 *
 * 欢迎页与完成页共用同一套排版，只有文案不同；间距属于该块自身的排版契约，
 * 由本函数持有，调用方只提供文案。
 *
 * @param title 主标题。
 * @param subtitle 副标题。
 */
@Composable
fun GuideBrandHeader(
    title: String,
    subtitle: String,
) {
    val colorScheme = MiuixTheme.colorScheme

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        GuideAppLogoSlot(modifier = Modifier.size(92.dp))
        Spacer(modifier = Modifier.height(28.dp))
        Text(
            text = title,
            style = MiuixTheme.textStyles.title1,
            color = colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = subtitle,
            style = MiuixTheme.textStyles.subtitle,
            color = colorScheme.onBackgroundVariant,
        )
    }
}

/** 绘制应用 Logo；平台未提供实现时不渲染。 */
@Composable
fun GuideAppLogoSlot(modifier: Modifier = Modifier) {
    LocalGuideAppLogo.current?.invoke(modifier)
}

/**
 * 引导页的淡入上滑包装。
 *
 * @param visible 是否可见。
 * @param durationMillis 动画时长。
 * @param content 内容。
 */
@Composable
fun GuideReveal(
    visible: Boolean,
    durationMillis: Int,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter =
            fadeIn(animationSpec = tween(durationMillis = durationMillis)) +
                slideInVertically(
                    animationSpec = tween(durationMillis = durationMillis),
                    initialOffsetY = { it / 3 },
                ),
    ) {
        content()
    }
}

/**
 * 引导页外壳：光晕背景、居中内容列，内容在 [delayMillis] 后淡入上滑。
 *
 * @param delayMillis 淡入前的等待毫秒数。
 * @param verticalArrangement 内容列的纵向排布。
 * @param content 内容，入参为淡入状态。
 */
@Composable
fun GuideScaffold(
    delayMillis: Long,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.(revealed: Boolean) -> Unit,
) {
    var revealed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(delayMillis.milliseconds)
        revealed = true
    }

    Box(modifier = Modifier.fillMaxSize()) {
        GuideGlowBackground(modifier = Modifier.fillMaxSize())

        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = verticalArrangement,
        ) {
            content(revealed)
        }
    }
}
