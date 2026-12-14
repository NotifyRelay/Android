package com.xzyht.notifyrelay.shared.ui.common.entry

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.shared.ui.common.layout.ScrollableTopAppBarPage
import com.xzyht.notifyrelay.shared.ui.common.layout.topAppBarScrollInset
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 分节条目页：小节标题加条目卡片，可点击时进入详情。
 *
 * 权限说明与开源许可共用本页，两者的差异只在数据与是否可点击：
 * 传入 [onEntryClick] 时条目可点进详情，传 null 时按编号只读展示。
 *
 * @param title 页面标题
 * @param onBack 返回动作
 * @param sections 小节
 * @param emptyText 全部小节都为空时的提示
 * @param clickable 条目是否可点进详情
 */
@Composable
fun InfoSectionsPage(
    title: String,
    onBack: () -> Unit,
    sections: List<InfoSection>,
    emptyText: String,
    clickable: Boolean,
) {
    var selected by remember { mutableStateOf<InfoEntry?>(null) }

    val current = selected
    if (clickable && current != null) {
        InfoEntryDetailPage(entry = current, onBack = { selected = null })
        return
    }

    val onClick: ((InfoEntry) -> Unit)? =
        if (clickable) {
            { entry -> selected = entry }
        } else {
            null
        }

    ScrollableTopAppBarPage(title = title, onBack = onBack) {
        val topInset = topAppBarScrollInset()
        if (sections.all { it.entries.isEmpty() }) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp)) {
                Text(
                    text = emptyText,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = topInset, bottom = 24.dp),
            ) {
                sections.forEach { section ->
                    if (section.entries.isNotEmpty()) {
                        item(key = "header-${section.title}") {
                            InfoSectionHeader(
                                title = section.title,
                                description = section.description,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                        item(key = "card-${section.title}") {
                            InfoEntryCard(
                                entries = section.entries,
                                onEntryClick = onClick,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
