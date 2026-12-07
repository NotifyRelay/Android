package com.xzyht.notifyrelay.shared.ui.pages.history

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.paging.compose.collectAsLazyPagingItems
import com.xzyht.notifyrelay.base.SuperIslandStorageKeys
import com.xzyht.notifyrelay.domain.feature.notification.history.SuperIslandHistoryEntry
import com.xzyht.notifyrelay.shared.feature.appslist.viewmodel.superIslandHistoryViewModel
import com.xzyht.notifyrelay.shared.feature.superisland.viewmodel.SuperIslandHistoryViewModel
import com.xzyht.notifyrelay.shared.platform.port.system.LocalClipboardPort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalPreferencePort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalSuperIslandDisplayPort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalToastPort
import com.xzyht.notifyrelay.shared.platform.port.system.displayHistoryEntry
import com.xzyht.notifyrelay.shared.ui.pages.superisland.SuperIslandHistoryListBlock
import com.xzyht.notifyrelay.shared.ui.pages.superisland.buildEntryCopyText
import com.xzyht.notifyrelay.shared.ui.pages.superisland.superIslandHistoryIcon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 历史条目复制的默认剪贴板标签。 */
private const val CLIPBOARD_LABEL = "super_island_entry"

/**
 * 超级岛历史页。
 *
 * 页面只依赖端口：剪贴板、提示与偏好均由宿主提供。
 * 「点击条目复刻超级岛」默认经 [LocalSuperIslandDisplayPort] 调起平台展示能力；宿主未提供端口时不响应点击。
 */
@Composable
fun SuperIslandHistoryScreen(
    onReplicaRequest: ((SuperIslandHistoryEntry) -> Unit)? = LocalSuperIslandDisplayPort.current?.let { port -> { entry: SuperIslandHistoryEntry -> port.displayHistoryEntry(entry) } },
    viewModel: SuperIslandHistoryViewModel = superIslandHistoryViewModel(),
) {
    val preferencePort = LocalPreferencePort.current
    val clipboardPort = LocalClipboardPort.current
    val toastPort = LocalToastPort.current

    var includeImageDataOnCopy by remember {
        mutableStateOf(preferencePort?.getBoolean(SuperIslandStorageKeys.COPY_IMAGE_DATA, false) ?: false)
    }

    val expandedGroups by viewModel.expandedGroupKeys.collectAsState()
    val appIconCache by viewModel.appIconCache.collectAsState()
    val groupEntriesCache by viewModel.groupEntriesCache.collectAsState()
    val pagingItems = viewModel.groupedPagingFlow.collectAsLazyPagingItems()

    val groupPackages =
        pagingItems.itemSnapshotList.items
            .map { it.packageName }
            .distinct()
    LaunchedEffect(groupPackages) {
        viewModel.preloadAppIcons(groupPackages)
    }

    // 图标按包名缓存一次，卡片只查表，不再各自挂 ViewModel 与 produceState；
    // 岛内自带的 app 图标优先于包名图标，见 superIslandHistoryIcon
    val packageIcons = appIconCache

    val colorScheme = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles
    val (deleteWidthPx, deleteWidth) = rememberDeleteSwipeWidth()

    val copyEntry: (SuperIslandHistoryEntry) -> Unit = { entry ->
        val content = buildEntryCopyText(entry, includeImageDataOnCopy)
        if (content.isBlank()) {
            toastPort.short("当前条目无可复制内容")
        } else if (clipboardPort.copyText(CLIPBOARD_LABEL, content)) {
            toastPort.short("已复制原始消息到剪贴板")
        } else {
            toastPort.short("复制失败")
        }
    }

    HistoryClearScaffold(
        showClearAction = pagingItems.itemCount > 0,
        onClear = { viewModel.clearHistory() },
        colorScheme = colorScheme,
        contentPadding = 12.dp,
        content = {
            SwitchPreference(
                title = "复制图片详细信息",
                checked = includeImageDataOnCopy,
                onCheckedChange = {
                    includeImageDataOnCopy = it
                    preferencePort?.putBoolean(SuperIslandStorageKeys.COPY_IMAGE_DATA, it)
                },
                modifier = Modifier.padding(bottom = 8.dp),
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (pagingItems.itemCount == 0) {
                Text(
                    "暂无超级岛历史记录",
                    style = textStyles.body2,
                    color = colorScheme.onSurfaceVariantSummary,
                )
            } else {
                SuperIslandHistoryListBlock(
                    pagingItems = pagingItems,
                    entriesOf = { group -> groupEntriesCache[group.packageName] ?: group.entries },
                    appIconFor = { entry, packageName -> superIslandHistoryIcon(entry, packageName, packageIcons) },
                    expandedGroups = expandedGroups,
                    includeImageDataOnCopy = includeImageDataOnCopy,
                    onToggleGroup = { packageName -> viewModel.toggleGroupExpansion(packageName) },
                    onDeleteGroup = { packageName -> viewModel.deleteGroup(packageName) },
                    onDeleteEntry = { id -> viewModel.deleteEntry(id) },
                    loadEntryDetail = { id -> viewModel.loadEntryDetail(id) },
                    deleteWidthPx = deleteWidthPx,
                    deleteWidth = deleteWidth,
                    onReplicaRequest = onReplicaRequest,
                    onCopyEntry = copyEntry,
                )
            }
        },
    )
}
