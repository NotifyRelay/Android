package com.xzyht.notifyrelay.superislandui.ui.island.big

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.superislandui.island.model.component.MediaProgress
import com.xzyht.notifyrelay.superislandui.island.model.component.MediaSessionData
import com.xzyht.notifyrelay.superislandui.island.model.core.ParamV2
import com.xzyht.notifyrelay.superislandui.island.model.template.PicInfo
import com.xzyht.notifyrelay.superislandui.ui.island.common.CommonImageCompose
import com.xzyht.notifyrelay.superislandui.ui.island.common.IslandGap
import com.xzyht.notifyrelay.superislandui.ui.island.common.IslandMetrics
import com.xzyht.notifyrelay.superislandui.ui.island.common.SuperIslandComposeRoot
import com.xzyht.notifyrelay.superislandui.ui.island.common.rememberSuperIslandImagePainter
import top.yukonga.miuix.kmp.basic.Text

/** 媒体封面在 picMap 中的键。 */
private const val COVER_PIC_KEY = "miui.focus.pic_cover"

/**
 * 超级岛展开态总装：按 paramV2 选择媒体大岛、摘要区或模板组件，并追加进度组件。
 *
 * 两个平台共用同一套分派；平台差异经回调与参数表达。
 *
 * @param paramV2 已解析的 param_v2；为空时回落到标题/正文
 * @param picMap 图片键值表
 * @param fallbackTitle 无 paramV2 时的标题
 * @param fallbackContent 无 paramV2 时的正文
 * @param mediaAppName 媒体类型时的应用名（同时作为设备名）
 * @param mediaProgress 媒体类型时的播放进度；为空时不显示进度条
 * @param mediaControlsVisible 媒体卡是否显示控制按钮
 * @param isOverlapping 卡片是否处于重叠提示态
 * @param onCopyVerificationCode 复制验证码回调；为空时不渲染复制按钮
 * @param onPlayPause 播放/暂停回调
 * @param onPrevious 上一首回调
 * @param onNext 下一首回调
 * @param onCollapseClick 收起回调
 * @param drawSurface 是否自行绘制卡片背景与圆角；由外部形态变换容器统一绘制表面时传 false
 * @param titleScrollEnabled 媒体类型时是否允许歌名滚动；false 时歌名停在起始位置并以省略号截断
 */
@Composable
fun SuperIslandTemplateCompose(
    paramV2: ParamV2?,
    picMap: Map<String, String>? = null,
    fallbackTitle: String? = null,
    fallbackContent: String? = null,
    mediaAppName: String? = null,
    mediaProgress: MediaProgress? = null,
    mediaControlsVisible: Boolean = true,
    isOverlapping: Boolean = false,
    onCopyVerificationCode: ((String) -> Unit)? = null,
    onPlayPause: () -> Unit = {},
    onPrevious: () -> Unit = {},
    onNext: () -> Unit = {},
    onCollapseClick: () -> Unit = {},
    drawSurface: Boolean = true,
    titleScrollEnabled: Boolean = true,
) {
    SuperIslandComposeRoot(
        content = {
            when {
                paramV2 == null -> {
                    FallbackCompose(
                        picMap = picMap,
                        title = fallbackTitle,
                        content = fallbackContent,
                    )
                }

                paramV2.business == "media" -> {
                    // 按展示内容记忆：本组件会随宿主重组重建会话对象，
                    // 逐次新建会让下游以对象为键的进度时钟反复重启
                    // 标题/正文优先取载荷文本，其次退回焦点文本组件的字段
                    val mediaTitle = fallbackTitle ?: paramV2.baseInfo?.title ?: paramV2.highlightInfo?.title
                    val mediaText = fallbackContent ?: paramV2.baseInfo?.content ?: paramV2.chatInfo?.content
                    val mediaSession =
                        remember(mediaAppName, mediaTitle, mediaText, picMap, mediaProgress) {
                            MediaSessionData(
                                packageName = mediaAppName.orEmpty(),
                                appName = mediaAppName,
                                title = mediaTitle.orEmpty(),
                                text = mediaText.orEmpty(),
                                coverUrl = picMap?.get(COVER_PIC_KEY) ?: picMap?.values?.firstOrNull(),
                                deviceName = mediaAppName.orEmpty(),
                                positionMs = mediaProgress?.positionMs,
                                durationMs = mediaProgress?.durationMs?.takeIf { it > 0L },
                                isPlaying = mediaProgress?.isPlaying ?: false,
                                sampledAtMs = mediaProgress?.sampledAtMs ?: 0L,
                            )
                        }
                    MediaIslandCompose(
                        mediaSession = mediaSession,
                        showControls = mediaControlsVisible,
                        // 载荷自带的按钮优先于内置的三个控制键
                        actions = paramV2.actions,
                        picMap = picMap,
                        onPlayPause = onPlayPause,
                        onPrevious = onPrevious,
                        onNext = onNext,
                        titleScrollEnabled = titleScrollEnabled,
                    )
                }

                hasFocusTemplateContent(paramV2) -> {
                    TemplateCompose(paramV2, picMap)
                }

                // 只有摘要数据（不展开的大岛/小岛）时才退回摘要区渲染
                paramV2.paramIsland != null -> {
                    ParamIslandCompose(
                        paramIsland = paramV2.paramIsland,
                        actions = paramV2.actions,
                        picMap = picMap,
                        onCopyVerificationCode = onCopyVerificationCode,
                    )
                }

                else -> {
                    TemplateCompose(paramV2, picMap)
                }
            }
        },
        isOverlapping = isOverlapping,
        drawSurface = drawSurface,
    )
}

/**
 * 焦点通知模板组件（展开态主体）是否存在。
 *
 * 进度组件 1/2/3 也算：它们向下拼接在主体之后，只有进度时同样属于焦点模板，
 * 不能退回摘要区渲染（摘要区的大岛是另一套版式）。
 */
fun hasFocusTemplateContent(paramV2: ParamV2): Boolean =
    paramV2.baseInfo != null ||
        paramV2.chatInfo != null ||
        paramV2.animTextInfo != null ||
        paramV2.iconTextInfo != null ||
        paramV2.highlightInfo != null ||
        paramV2.picInfo != null ||
        paramV2.highlightInfoV3 != null ||
        paramV2.hintInfo != null ||
        paramV2.textButton != null ||
        paramV2.progressInfo != null ||
        paramV2.multiProgressInfo != null ||
        !paramV2.actions.isNullOrEmpty()

/** 无 paramV2 时的兜底：A 区焦点图标 + 标题/正文。 */
@Composable
private fun FallbackCompose(
    picMap: Map<String, String>?,
    title: String?,
    content: String?,
) {
    Box(modifier = Modifier.padding(16.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            CommonImageCompose(
                picKey = null,
                picMap = picMap,
                size = IslandMetrics.ICON_SIZE,
                isFocusIcon = true,
                contentDescription = null,
            )

            Column(modifier = Modifier.padding(start = 8.dp)) {
                if (!title.isNullOrEmpty()) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = IslandMetrics.BODY_FONT,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                if (!content.isNullOrEmpty()) {
                    Text(
                        text = content,
                        color = Color(0xFFDDDDDD),
                        fontSize = IslandMetrics.CAPTION_FONT,
                    )
                }
            }
        }
    }
}

/** 模板中倒计时带图组件的固定类型值。 */
private const val COUNTDOWN_PIC_TYPE = 5

/**
 * 识别图形：按模板类型取尺寸，宽图形按最大宽高比截断。
 *
 * type=1 为应用图标（与功能图标同档），2 为中等尺寸图形（宽高比上限 1.45:1），
 * 3 为大尺寸图形（宽高比上限 2.2:1），5 为倒计时带图。宽图形不能按正方形绘制，否则会被压扁。
 */
@Composable
private fun PicInfoGraphic(
    picInfo: PicInfo,
    picMap: Map<String, String>?,
) {
    val height =
        when (picInfo.type) {
            3 -> 64.dp
            2 -> 44.dp
            else -> 24.dp
        }
    val maxRatio =
        when (picInfo.type) {
            3 -> 2.2f
            2 -> 1.45f
            else -> 1f
        }
    // 倒计时带图（type=5）自带数字，交给完整组件渲染，不能只画图
    if (picInfo.type == COUNTDOWN_PIC_TYPE) {
        PicInfoCompose(picInfo, picMap)
        return
    }
    val painter = picInfo.pic?.let { rememberSuperIslandImagePainter(url = null, picMap = picMap, iconKey = it) }
    if (painter == null) {
        CommonImageCompose(picKey = picInfo.pic, picMap = picMap, size = height)
        return
    }
    // 图上宽高比超过模板上限时按上限裁切，避免占掉整行
    val intrinsic = painter.intrinsicSize
    val ratio =
        if (intrinsic.height > 0f) (intrinsic.width / intrinsic.height).coerceIn(1f, maxRatio) else 1f
    Image(
        painter = painter,
        contentDescription = null,
        // 圆角取图形尺寸的四分之一：模板对图标与图形给同一条圆角规则
        modifier =
            Modifier
                .height(height)
                .width(height * ratio)
                .clip(RoundedCornerShape(height / 4)),
        contentScale = ContentScale.Crop,
    )
}

/** 组合模板：主内容组件 + 右侧识别图形 + 底部按钮区。 */
@Composable
private fun TemplateCompose(
    paramV2: ParamV2,
    picMap: Map<String, String>?,
) {
    val hasPrimaryContent =
        paramV2.baseInfo != null ||
            paramV2.chatInfo != null ||
            paramV2.animTextInfo != null ||
            paramV2.iconTextInfo != null ||
            paramV2.highlightInfo != null
    val hasPicInfo = paramV2.picInfo != null
    val hasButton =
        paramV2.highlightInfoV3 != null ||
            paramV2.hintInfo != null ||
            paramV2.textButton != null ||
            !paramV2.actions.isNullOrEmpty()

    if (!hasPrimaryContent && !hasPicInfo && !hasButton) {
        Box(modifier = Modifier.padding(16.dp)) {
            Text(text = "未支持的模板", color = Color.White)
        }
        return
    }

    // 模板的两种拼接方向：
    // 向右拼接（或本身就是主体）：文本、IM图文、强调图文、新图文、封面、动画文本、识别图形、按钮组件1；
    // 向下拼接：进度组件 1/2/3 与按钮组件 2/3/4/5。
    Column(modifier = Modifier.fillMaxWidth()) {
        if (hasPrimaryContent || hasPicInfo) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                // 识别图形贴顶：它与文本首行对齐，不随多行文本居中
                verticalAlignment = Alignment.Top,
            ) {
                // 文本类组件占满剩余宽度；只有识别图形时它自己就是整行内容，不能再撑满
                val contentModifier = if (hasPrimaryContent) Modifier.weight(1f) else Modifier
                Box(modifier = contentModifier) {
                    when {
                        paramV2.baseInfo != null -> BaseInfoCompose(paramV2.baseInfo, picMap)
                        paramV2.chatInfo != null -> ChatInfoCompose(paramV2, picMap)
                        paramV2.animTextInfo != null -> AnimTextInfoCompose(paramV2.animTextInfo, picMap)
                        paramV2.iconTextInfo != null -> IconTextInfoCompose(paramV2.iconTextInfo, picMap)
                        paramV2.highlightInfo != null -> HighlightInfoCompose(paramV2.highlightInfo, picMap)
                        paramV2.picInfo != null -> PicInfoCompose(paramV2.picInfo, picMap)
                    }
                }

                // 识别图形与按钮组件1 向右拼接：与本行内容并排。
                // IM 图文的主图块与右侧图块是同一图位，两者要在同一水平线上，
                // 因此有 chatInfo 时整行改用居中对齐；其余情况识别图形仍贴顶对齐文本首行。
                if (hasPicInfo && hasPrimaryContent) {
                    Spacer(modifier = Modifier.width(IslandGap.Icon))
                    PicInfoGraphic(picInfo = paramV2.picInfo, picMap = picMap)
                }
                if (!paramV2.actions.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.width(IslandGap.Icon))
                    Box(modifier = if (paramV2.chatInfo != null) Modifier.align(Alignment.CenterVertically) else Modifier) {
                        ActionCompose(paramV2.actions, picMap, inline = true)
                    }
                }
            }
        }

        // 向下拼接的组件：进度组件 1/2/3 与按钮组件 2/3/5 共享同一条分割线与间距。
        // 进度组件排在按钮组件之前——模板里进度是内容的一部分，按钮是操作。
        val hasStackedProgress =
            paramV2.multiProgressInfo != null ||
                paramV2.progressInfo != null
        val hasStackedButton =
            paramV2.highlightInfoV3 != null ||
                paramV2.hintInfo != null ||
                paramV2.textButton != null
        if (hasStackedProgress || hasStackedButton) {
            if (hasPrimaryContent || hasPicInfo) {
                Spacer(modifier = Modifier.height(IslandMetrics.BASE_UNIT * 0.062f))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color(0x33FFFFFF)),
                )
                Spacer(modifier = Modifier.height(IslandMetrics.BASE_UNIT * 0.021f))
            }
            when {
                paramV2.multiProgressInfo != null ->
                    MultiProgressCompose(
                        paramV2.multiProgressInfo,
                        picMap = picMap,
                        business = paramV2.business,
                    )

                paramV2.progressInfo != null -> ProgressCompose(paramV2.progressInfo, picMap)
            }
            when {
                paramV2.highlightInfoV3 != null -> HighlightInfoV3Compose(paramV2.highlightInfoV3, picMap)
                paramV2.hintInfo != null -> HintInfoCompose(paramV2.hintInfo, picMap)
                paramV2.textButton != null -> TextButtonCompose(paramV2.textButton)
            }
        }
    }
}
