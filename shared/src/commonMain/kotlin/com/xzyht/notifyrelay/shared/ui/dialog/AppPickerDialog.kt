package com.xzyht.notifyrelay.shared.ui.dialog

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.domain.feature.appslist.model.LocalAppInfo
import com.xzyht.notifyrelay.shared.feature.appslist.viewmodel.AppPickerViewModel
import com.xzyht.notifyrelay.shared.feature.appslist.viewmodel.appPickerViewModel
import com.xzyht.notifyrelay.shared.ui.common.filetype.FileTypeIcon
import com.xzyht.notifyrelay.shared.ui.common.filetype.FileTypeResolver
import com.xzyht.notifyrelay.shared.ui.common.glass.AppBottomSheet
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.SearchBar
import top.yukonga.miuix.kmp.basic.SearchClearButton
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 应用选择的弹窗。
 *
 * 以底部抽屉承载整个选择流程：顶部是系统应用开关与搜索框，其下是结果列表。
 */
@Composable
fun AppPickerDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    onAppSelected: (String) -> Unit,
    viewModel: AppPickerViewModel = appPickerViewModel(),
    title: String = "选择应用",
) {
    if (!visible) return

    var showSystemApps by rememberSaveable { mutableStateOf(true) }
    var appSearchQuery by rememberSaveable { mutableStateOf("") }

    // 监听已安装应用仓库的状态
    val isLoading by viewModel.isLoading.collectAsState()
    val allApps by viewModel.apps.collectAsState()
    val iconUpdateKey by viewModel.iconUpdateKey.collectAsState()

    // 计算过滤后的应用列表
    val filteredApps by remember(allApps, appSearchQuery, showSystemApps) {
        derivedStateOf {
            viewModel.filteredApps(appSearchQuery, showSystemApps)
        }
    }

    LaunchedEffect(visible) {
        if (visible && !viewModel.isDataLoaded()) {
            viewModel.loadApps()
        }
    }

    val onPicked: (String) -> Unit = { pkg ->
        onAppSelected(pkg)
        appSearchQuery = ""
    }

    AppBottomSheet(show = visible, title = title, onDismissRequest = {
        appSearchQuery = ""
        onDismiss()
    }, content = { _ ->
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
            ) {
                Switch(
                    checked = showSystemApps,
                    onCheckedChange = { showSystemApps = it },
                    modifier = Modifier.padding(end = 4.dp),
                )
                Text("显示系统应用", style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.onSurface)
            }

            var searchExpanded by remember { mutableStateOf(false) }
            SearchBar(
                inputField = {
                    InputField(
                        query = appSearchQuery,
                        onQueryChange = { appSearchQuery = it },
                        onSearch = { },
                        expanded = searchExpanded,
                        onExpandedChange = { searchExpanded = it },
                        label = "搜索应用/包名",
                        trailingIcon =
                            if (appSearchQuery.isNotEmpty()) {
                                {
                                    SearchClearButton(
                                        onClick = { appSearchQuery = "" },
                                        contentDescription = "清除搜索",
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                    )
                                }
                            } else {
                                null
                            },
                    )
                },
                expanded = true,
                onExpandedChange = { },
            ) {}

            AppPickerResults(
                isLoading = isLoading,
                allAppsEmpty = allApps.isEmpty(),
                filteredApps = filteredApps,
                query = appSearchQuery,
                iconUpdateKey = iconUpdateKey,
                viewModel = viewModel,
                onPicked = onPicked,
            )
        }
    })
}

/**
 * 应用列表：加载态、空结果与结果条目共用同一渲染入口。
 *
 * @param isLoading 是否正在加载应用列表。
 * @param allAppsEmpty 已加载的应用列表是否为空。
 * @param filteredApps 按搜索词过滤后的应用列表。
 * @param query 当前搜索词；用于判断是否提供「添加自定义包名」条目。
 * @param iconUpdateKey 图标缓存版本号；变化时重新加载图标。
 * @param viewModel 应用列表来源。
 * @param onPicked 选中某个包名时的回调。
 * @param listState 列表滚动状态；为空时列表自行创建。
 */
@Composable
private fun AppPickerResults(
    isLoading: Boolean,
    allAppsEmpty: Boolean,
    filteredApps: List<LocalAppInfo>,
    query: String,
    iconUpdateKey: Pair<String, Long>?,
    viewModel: AppPickerViewModel,
    onPicked: (String) -> Unit,
    listState: LazyListState? = null,
) {
    if (isLoading || allAppsEmpty) {
        // 显示加载提示在应用列表区域
        Box(Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 400.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                InfiniteProgressIndicator(
                    size = 48.dp,
                    color = MiuixTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text("正在加载应用列表...", style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.onSurfaceSecondary)
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.heightIn(max = 400.dp),
        state = listState ?: rememberLazyListState(),
    ) {
        if (filteredApps.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                    Text("没有匹配的应用", style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.onSurfaceSecondary)
                }
            }
        } else {
            items(filteredApps, key = { it.packageName }) { appInfo: LocalAppInfo ->
                val pkg = appInfo.packageName
                val label = appInfo.appName.ifBlank { pkg }
                var iconBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

                // 异步加载图标
                LaunchedEffect(iconUpdateKey, pkg) {
                    viewModel.loadIcon(pkg) { icon ->
                        iconBitmap = icon
                    }
                }
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                onPicked(pkg)
                            }.padding(horizontal = 4.dp, vertical = 6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (iconBitmap != null) {
                            Image(bitmap = iconBitmap!!, contentDescription = null, modifier = Modifier.size(22.dp))
                        } else {
                            FileTypeIcon(type = FileTypeResolver.APK, iconSize = 22.dp)
                        }
                        Column(modifier = Modifier.padding(start = 8.dp)) {
                            Text(label, style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.onSurface)
                            Text(pkg, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceSecondary, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(top = 8.dp),
                        color = MiuixTheme.colorScheme.dividerLine,
                        thickness = 0.7.dp,
                    )
                }
            }

            if (query.isNotBlank() && filteredApps.none { app: LocalAppInfo -> app.packageName == query } && query.matches(Regex("[a-zA-Z0-9_.]+"))) {
                item {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onPicked(query)
                                }.padding(horizontal = 4.dp, vertical = 10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FileTypeIcon(type = FileTypeResolver.APK, iconSize = 22.dp)
                            Text(
                                "添加自定义包名：$query",
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
