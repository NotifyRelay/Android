package github.xzynine.superislandui.floating.bigisland.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import github.xzynine.superislandui.floating.common.CircularProgressCompose
import github.xzynine.superislandui.floating.common.IslandMetrics
import github.xzynine.superislandui.floating.common.rememberSuperIslandImagePainter
import github.xzynine.superislandui.floating.common.rememberTimerText
import github.xzynine.superislandui.model.core.ParamV2
import notifyrelay.base.util.ColorUtils
import notifyrelay.base.util.SuperIslandImageUtils
import top.yukonga.miuix.kmp.basic.Text

/** 头像边长：模板要求头像不小于 224px，卡内按 60dp 显示。 */
private val CHAT_AVATAR_SIZE = 60.dp

/** 头像圆角：取边长的四分之一。 */
private val CHAT_AVATAR_CORNER = 15.dp

/** 应用图标徽标边长。 */
private val CHAT_BADGE_SIZE = 22.dp

/** 徽标圆角。 */
private val CHAT_BADGE_CORNER = 6.dp

/** 头像与文本之间的间距。 */
private val CHAT_TEXT_GAP = 14.dp

/**
 * IM图文组件（chatInfo）Compose 实现
 * 版式（MD 结构图）：圆角方形头像（右下角叠加应用图标徽标）+ 主要文本 + 次要文本
 */
@Composable
fun ChatInfoCompose(
    paramV2: ParamV2,
    picMap: Map<String, String>?,
) {
    val chatInfo = paramV2.chatInfo ?: return

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 头像（圆角方形，圆角取尺寸 1/4）+ 右下角应用图标徽标
        val avatarUrl = chatInfo.picProfile?.let { picMap?.get(it) }
        // 应用图标：优先自定义 appIconPkg，其次系统注入的桌面图标
        val badgeUrl =
            chatInfo.appIconPkg?.let { picMap?.get(it) }
                ?: picMap?.get("miui.focus.pic_app_icon")
        if (!avatarUrl.isNullOrEmpty() || !badgeUrl.isNullOrEmpty()) {
            Box(modifier = Modifier.size(CHAT_AVATAR_SIZE)) {
                if (!avatarUrl.isNullOrEmpty()) {
                    rememberSuperIslandImagePainter(avatarUrl)?.let {
                        Image(
                            painter = it,
                            contentDescription = null,
                            modifier =
                                Modifier
                                    .size(CHAT_AVATAR_SIZE)
                                    .clip(RoundedCornerShape(CHAT_AVATAR_CORNER)),
                        )
                    }
                }
                if (!badgeUrl.isNullOrEmpty()) {
                    rememberSuperIslandImagePainter(badgeUrl)?.let {
                        Image(
                            painter = it,
                            contentDescription = null,
                            modifier =
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(CHAT_BADGE_SIZE)
                                    .clip(RoundedCornerShape(CHAT_BADGE_CORNER)),
                        )
                    }
                }
            }
        }

        // 圆形进度条（IM + 进度场景，从 actions/progressInfo 获取）
        val actionWithProgress = paramV2.actions?.firstOrNull { it.progressInfo != null }
        val progressInfo = actionWithProgress?.progressInfo ?: paramV2.progressInfo

        if (progressInfo != null) {
            Spacer(modifier = Modifier.width(IslandMetrics.BASE_UNIT * 0.083f))

            val progressColor = ColorUtils.parseColor(progressInfo.colorProgress) ?: 0xFF3482FF.toInt()
            val trackColor =
                ColorUtils.parseColor(progressInfo.colorProgressEnd)
                    ?: ((progressColor and 0x00FFFFFF) or (0x33 shl 24))

            CircularProgressCompose(
                progress = progressInfo.progress,
                colorReach = Color(progressColor),
                colorUnReach = Color(trackColor),
                strokeWidth = 3.5.dp,
                size = IslandMetrics.ICON_SIZE * 2f,
                isCCW = progressInfo.isCCW == true,
            )
        }

        // 文本内容
        Column(modifier = Modifier.weight(1f)) {
            // 计时信息优先于静态主文本：模板里 timerInfo 与 title 二选一。
            // 计时文本是组合函数，必须先无条件取值再决定用哪一份，不能在分支里调用
            val timer = chatInfo.timerInfo
            val titleText: String? =
                if (timer != null) {
                    rememberTimerText(timer)
                } else {
                    chatInfo.title
                }
            titleText?.let { text ->
                Text(
                    text = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString(text),
                    color = Color(ColorUtils.parseColor(chatInfo.colorTitle) ?: 0xFFFFFFFF.toInt()),
                    fontSize = IslandMetrics.TITLE_FONT,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    modifier = Modifier.padding(start = CHAT_TEXT_GAP),
                )
            }

            chatInfo.content?.let {
                Text(
                    text = SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString(it),
                    color = Color(ColorUtils.parseColor(chatInfo.colorContent) ?: 0xFFDDDDDD.toInt()),
                    fontSize = IslandMetrics.BODY_FONT,
                    maxLines = 1,
                    modifier = Modifier.padding(start = CHAT_TEXT_GAP),
                )
            }
        }
    }
}
