package com.xzyht.notifyrelay.superislandui.ui.island.big

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.base.util.text.ColorUtils
import com.xzyht.notifyrelay.superislandui.island.model.component.ActionInfo
import com.xzyht.notifyrelay.superislandui.island.model.core.ParamIsland
import com.xzyht.notifyrelay.superislandui.ui.island.common.CircularProgressCompose
import com.xzyht.notifyrelay.superislandui.ui.island.common.CommonImageCompose
import com.xzyht.notifyrelay.superislandui.ui.island.common.IslandGap
import com.xzyht.notifyrelay.superislandui.ui.island.common.IslandMetrics
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton

/**
 * 小岛图标：图标本身即容器内容；有进度时沿图标外圈画进度环，有角标时叠在右下角。
 *
 * @param iconKey 主图标在 pics 中的键
 * @param picMap 图片键值表
 * @param progress 进度 0-100；为空时不画进度环
 * @param progressColor 进度环颜色
 * @param smallIconKey 角标小图标的键
 */
@Composable
private fun SmallIslandIcon(
    iconKey: String,
    picMap: Map<String, String>?,
    progress: Int?,
    progressColor: String?,
    progressIsCCW: Boolean?,
    smallIconKey: String?,
) {
    Box(modifier = Modifier.size(SMALL_ICON_SIZE), contentAlignment = Alignment.Center) {
        CommonImageCompose(
            picKey = iconKey,
            picMap = picMap,
            size = SMALL_ICON_SIZE - 6.dp,
            isFocusIcon = false,
            contentDescription = null,
        )
        if (progress != null) {
            CircularProgressCompose(
                progress = progress,
                colorReach = Color(ColorUtils.parseColor(progressColor) ?: 0xFF3482FF.toInt()),
                colorUnReach = Color(0x33FFFFFF),
                strokeWidth = 2.dp,
                size = SMALL_ICON_SIZE,
                isCCW = progressIsCCW == true,
            )
        }
        if (!smallIconKey.isNullOrBlank()) {
            Box(modifier = Modifier.align(Alignment.BottomEnd)) {
                CommonImageCompose(
                    picKey = smallIconKey,
                    picMap = picMap,
                    size = SMALL_BADGE_SIZE,
                    isFocusIcon = false,
                    contentDescription = null,
                )
            }
        }
    }
}

/** 小岛图标边长。 */
private val SMALL_ICON_SIZE = 36.dp

/** 角标小图标边长。 */
private val SMALL_BADGE_SIZE = 12.dp

/**
 * ParamIsland（摘要区）的 Compose 实现。
 *
 * 小岛区展示文本与进度，大岛区展示左/右图标与文本；
 * 验证码的复制动作由平台注入 [onCopyVerificationCode]，为空时不渲染复制按钮。
 *
 * @param paramIsland 摘要区数据
 * @param modifier 修饰符
 * @param actions 动作列表（取其中的「复制」文案）
 * @param picMap 图片键值表
 * @param onCopyVerificationCode 复制验证码回调，参数为验证码文本
 */
@Composable
fun ParamIslandCompose(
    paramIsland: ParamIsland,
    modifier: Modifier = Modifier,
    actions: List<ActionInfo>? = null,
    picMap: Map<String, String>? = null,
    onCopyVerificationCode: ((String) -> Unit)? = null,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(8.dp),
    ) {
        // 小岛区：模板只有图标、图标组合（图标 + 进度环 + 角标）与图标文本三类
        paramIsland.smallIslandArea?.let { smallArea ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!smallArea.iconKey.isNullOrBlank()) {
                    SmallIslandIcon(
                        iconKey = smallArea.iconKey,
                        picMap = picMap,
                        progress = smallArea.progressInfo?.progress,
                        progressColor = smallArea.progressInfo?.colorProgress,
                        progressIsCCW = smallArea.progressInfo?.isCCW,
                        smallIconKey = smallArea.smallIconKey,
                    )
                }

                if (!smallArea.primaryText.isNullOrBlank()) {
                    Column(modifier = Modifier.padding(start = 8.dp)) {
                        Text(
                            text = smallArea.primaryText,
                            color = Color.White,
                            fontSize = IslandMetrics.BODY_FONT,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                        smallArea.secondaryText?.let {
                            Text(
                                text = it,
                                color = Color.Gray,
                                fontSize = IslandMetrics.CAPTION_FONT,
                                maxLines = 1,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }
            }
        }

        // 大岛区
        paramIsland.bigIslandArea?.let { bigArea ->
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (!bigArea.leftImage.isNullOrBlank()) {
                        CommonImageCompose(
                            picKey = bigArea.leftImage,
                            picMap = picMap,
                            size = IslandMetrics.ICON_SIZE * 1.7f,
                        )
                        Spacer(modifier = Modifier.width(IslandGap.Icon))
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        bigArea.primaryText?.let {
                            Text(
                                text = it,
                                color = Color.White,
                                fontSize = IslandMetrics.BODY_FONT,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        bigArea.secondaryText?.let {
                            Text(
                                text = it,
                                color = Color.Gray,
                                fontSize = IslandMetrics.CAPTION_FONT,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }

                    if (bigArea.isVerificationCode && onCopyVerificationCode != null) {
                        val copyAction =
                            actions?.find { it.actionTitle?.contains("复制") == true }
                                ?: ActionInfo(actionTitle = "复制")
                        val code = bigArea.verificationCode ?: bigArea.primaryText
                        if (!code.isNullOrBlank()) {
                            Spacer(modifier = Modifier.width(IslandGap.Inline))
                            TextButton(
                                text = copyAction.actionTitle ?: "复制",
                                onClick = { onCopyVerificationCode(code) },
                            )
                        }
                    }

                    if (!bigArea.rightImage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(IslandGap.Icon))
                        CommonImageCompose(
                            picKey = bigArea.rightImage,
                            picMap = picMap,
                            size = IslandMetrics.ICON_SIZE * 1.7f,
                        )
                    }
                }
            }
        }
    }
}
