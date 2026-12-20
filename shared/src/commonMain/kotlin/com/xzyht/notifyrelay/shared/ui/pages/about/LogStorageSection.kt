package com.xzyht.notifyrelay.shared.ui.pages.about

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.base.log.LogFileStore
import com.xzyht.notifyrelay.base.log.LogStorageInfo
import com.xzyht.notifyrelay.shared.ui.common.format.bytesToReadable
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 关于页的日志存储区块。
 *
 * 只负责展示与触发动作；目录打开、导出等平台行为通过回调注入，
 * 保证两端共用同一份界面实现。
 *
 * @param onOpenDirectory 打开日志目录
 * @param onExport 导出全部分片
 * @param refreshKey 变化时重新读取存储信息
 */
@Composable
fun LogStorageSection(
    onOpenDirectory: () -> Unit,
    onExport: () -> Unit,
    refreshKey: Int = 0,
) {
    val colorScheme = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles

    var info by remember { mutableStateOf<LogStorageInfo?>(null) }

    LaunchedEffect(refreshKey) {
        info = LogFileStore.storageInfo()
    }

    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = "运行日志",
        style = textStyles.main,
        color = colorScheme.onSurfaceSecondary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )

    val storage = info
    val summary =
        if (storage == null) {
            "日志通道未初始化"
        } else {
            buildString {
                append("保留 ").append(storage.retentionDays).append(" 天 · ")
                append(storage.fileCount).append(" 个分片 · ")
                append(bytesToReadable(storage.totalBytes))
                append("\n单文件上限 ").append(bytesToReadable(storage.maxFileBytes))
                append("\n").append(storage.directory)
            }
        }

    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        ArrowPreference(
            title = "日志存储",
            summary = summary,
            onClick = onOpenDirectory,
        )
        ArrowPreference(
            title = "导出日志",
            summary = "打包全部分片，便于反馈问题",
            onClick = onExport,
        )
    }
}
