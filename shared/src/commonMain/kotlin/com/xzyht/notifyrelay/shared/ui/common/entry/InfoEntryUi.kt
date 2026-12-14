package com.xzyht.notifyrelay.shared.ui.common.entry

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.shared.ui.common.layout.ScrollableTopAppBarPage
import com.xzyht.notifyrelay.shared.ui.common.layout.topAppBarScrollInset
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 条目卡片：一组条目排在一张卡片里，行间有分隔线。
 *
 * 同一个组件承载两种状态，由 [onEntryClick] 决定：
 * - 为 null 时按编号只读展示，用于引导页的权限声明；
 * - 非 null 时可点击进入详情，用于关于页的开源许可。
 *
 * 排版属于该卡片自身的契约，调用方只提供条目与点击动作。
 *
 * @param entries 条目
 * @param onEntryClick 点击动作；null 表示只读
 * @param modifier 卡片修饰符
 */
@Composable
fun InfoEntryCard(
    entries: List<InfoEntry>,
    onEntryClick: ((InfoEntry) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MiuixTheme.colorScheme
    Card(modifier = modifier.fillMaxWidth()) {
        if (onEntryClick == null) {
            NumberedColumn(entries)
        } else {
            Column {
                entries.forEachIndexed { index, entry ->
                    BasicComponent(
                        title = entry.title,
                        summary = entry.summary,
                        onClick = { onEntryClick(entry) },
                    )
                    if (index != entries.lastIndex) {
                        HorizontalDivider(color = colorScheme.dividerLine, thickness = 1.dp)
                    }
                }
            }
        }
    }
}

/**
 * 只读状态下的编号排布：序号、标题与说明。
 *
 * @param entries 条目
 */
@Composable
private fun NumberedColumn(entries: List<InfoEntry>) {
    val colorScheme = MiuixTheme.colorScheme
    Column(modifier = Modifier.padding(16.dp)) {
        entries.forEachIndexed { index, entry ->
            Row(modifier = Modifier.padding(vertical = 6.dp)) {
                Text(
                    text = "${index + 1}.",
                    style = MiuixTheme.textStyles.body1,
                    color = colorScheme.primary,
                    modifier = Modifier.width(24.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.title,
                        style = MiuixTheme.textStyles.body1,
                        color = colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = entry.summary,
                        style = MiuixTheme.textStyles.body2,
                        color = colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}

/**
 * 条目详情：标题、正文与外链按钮。
 *
 * @param entry 条目
 * @param onBack 返回动作
 */
@Composable
fun InfoEntryDetailPage(
    entry: InfoEntry,
    onBack: () -> Unit,
) {
    val colorScheme = MiuixTheme.colorScheme
    val uriHandler = LocalUriHandler.current

    ScrollableTopAppBarPage(title = entry.title, onBack = onBack) {
        val topInset = topAppBarScrollInset()
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, top = topInset + 16.dp, end = 20.dp, bottom = 16.dp),
        ) {
            if (entry.summary.isNotBlank()) {
                Text(
                    text = entry.summary,
                    style = MiuixTheme.textStyles.body2,
                    color = colorScheme.onSurfaceVariantSummary,
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
            if (entry.detail.isNotBlank()) {
                Text(
                    text = entry.detail,
                    style = MiuixTheme.textStyles.body1,
                    color = colorScheme.onSurface,
                )
            }
            val url = entry.url
            if (!url.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = { runCatching { uriHandler.openUri(url) } },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = "打开链接", style = MiuixTheme.textStyles.button)
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

/**
 * 小节标题：标题加一行说明；说明为空时只渲染标题。
 *
 * @param title 标题
 * @param description 说明
 * @param modifier 修饰符
 */
@Composable
fun InfoSectionHeader(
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
        if (description.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MiuixTheme.textStyles.body2,
                color = colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
