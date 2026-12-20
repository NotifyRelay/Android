package com.xzyht.notifyrelay.shared.ui.common.layout

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.shared.ui.common.theme.UiSpacing
import top.yukonga.miuix.kmp.basic.SmallTitle

/**
 * 小标题。
 *
 * @param text 标题文本
 * @param showLeadingSpacer 是否在标题前留出与前一组内容的间隔
 */
@Composable
fun SectionSmallTitle(
    text: String,
    showLeadingSpacer: Boolean = true,
) {
    if (showLeadingSpacer) {
        Spacer(Modifier.height(UiSpacing.SectionTitleLeadingGap))
    }
    SmallTitle(
        text = text,
        insideMargin = PaddingValues(16.dp, 8.dp),
    )
}
