package com.xzyht.notifyrelay.shared.ui.pages.history

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.shared.feature.appslist.viewmodel.AppIconViewModel
import com.xzyht.notifyrelay.shared.feature.appslist.viewmodel.appIconViewModel
import com.xzyht.notifyrelay.shared.ui.common.filetype.FileTypeIcon
import com.xzyht.notifyrelay.shared.ui.common.filetype.FileTypeResolver
import com.xzyht.notifyrelay.shared.ui.common.glass.AppBottomSheet
import com.xzyht.notifyrelay.shared.ui.common.glass.rememberAppTextFieldState
import com.xzyht.notifyrelay.shared.ui.dialog.AppPickerDialog
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 通用黑名单条目（keyword 可空，packageName 可空）
 */
data class FilterEntryItem(
    val keyword: String,
    val packageName: String,
)

/**
 * 名单配置区（提取自本机过滤黑名单 UI，供本地/远程过滤复用）
 * 包含：关键词输入 + 选择应用 + 添加，默认黑名单与手动黑名单抽屉（SwitchPreference 开关 + 删除）
 *
 * @param defaultEntries 内置默认条目（为空则不显示默认黑名单入口）
 * @param manualEntries 手动条目（为空则不显示手动黑名单入口）
 * @param entryEnabled 条目开关状态
 * @param onEntryEnabledChange 开关切换回调（null 时开关不可切换，如远程黑白名单模式）
 * @param onAddEntry 添加条目（关键词、包名）
 * @param onRemoveEntry 删除手动条目
 */
@Composable
fun FilterListSection(
    defaultEntries: List<FilterEntryItem> = emptyList(),
    manualEntries: List<FilterEntryItem>,
    entryEnabled: (FilterEntryItem) -> Boolean = { true },
    onEntryEnabledChange: ((FilterEntryItem, Boolean) -> Unit)? = null,
    onAddEntry: (keyword: String, packageName: String) -> Unit,
    onRemoveEntry: (FilterEntryItem) -> Unit,
    viewModel: AppIconViewModel = appIconViewModel(),
) {
    // 关键词与已选应用都是尚未提交的输入：旋转后保留，添加成功才清空
    var newKeyword by rememberSaveable { mutableStateOf("") }
    val newKeywordState = rememberAppTextFieldState(newKeyword) { newKeyword = it }
    var newPackage by rememberSaveable { mutableStateOf("") }
    // 图标是派生显示，重建后按已保留的包名重新取
    var newPackageIcon by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(newPackage) {
        if (newPackage.isNotBlank() && newPackageIcon == null) {
            viewModel.loadIcon(newPackage) { icon -> newPackageIcon = icon }
        }
    }
    var showBuiltinSheet by rememberSaveable { mutableStateOf(false) }
    var showCustomSheet by rememberSaveable { mutableStateOf(false) }
    var showAppPickerDialog by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 文本输入独占一行，避免被按钮压缩
        TextField(
            state = newKeywordState,
            label = "关键词(可空)",
            colors = TextFieldDefaults.textFieldColors(backgroundColor = MiuixTheme.colorScheme.surfaceContainerHighest),
            textStyle = MiuixTheme.textStyles.main.copy(color = MiuixTheme.colorScheme.onSurfaceContainerHighest),
            modifier = Modifier.fillMaxWidth(),
            lineLimits = TextFieldLineLimits.SingleLine,
        )

        // 按钮行：选择应用与添加
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { showAppPickerDialog = true },
                colors = ButtonDefaults.buttonColors(),
            ) {
                if (newPackage.isBlank()) {
                    Text("选择应用(可空)")
                } else {
                    newPackageIcon?.let { bmp ->
                        Image(
                            bitmap = bmp,
                            contentDescription = "已选应用图标",
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text("已选")
                }
            }

            Button(
                onClick = {
                    onAddEntry(newKeyword.trim(), newPackage.trim())
                    newKeyword = ""
                    newPackage = ""
                    newPackageIcon = null
                },
                enabled = newKeyword.isNotBlank() || newPackage.isNotBlank(),
                colors = if (newKeyword.isNotBlank() || newPackage.isNotBlank()) ButtonDefaults.buttonColorsPrimary() else ButtonDefaults.buttonColors(),
            ) {
                Text("添加")
            }
        }

        // 默认黑名单（内置条目）
        if (defaultEntries.isNotEmpty()) {
            ArrowPreference(
                title = "默认黑名单",
                summary = "共 ${defaultEntries.size} 项",
                onClick = { showBuiltinSheet = true },
            )
        }

        // 手动黑名单（自定义条目）
        if (manualEntries.isNotEmpty()) {
            ArrowPreference(
                title = "手动黑名单",
                summary = "共 ${manualEntries.size} 项",
                onClick = { showCustomSheet = true },
            )
        }
    }

    // 应用选择弹窗
    AppPickerDialog(
        visible = showAppPickerDialog,
        onDismiss = { showAppPickerDialog = false },
        onAppSelected = { packageName ->
            newPackage = packageName
            newPackageIcon = null
            viewModel.loadIcon(packageName) { icon ->
                newPackageIcon = icon
            }
        },
        title = "选择要过滤的应用",
    )

    // 默认黑名单底部抽屉
    AppBottomSheet(
        show = showBuiltinSheet,
        title = "默认黑名单",
        onDismissRequest = { showBuiltinSheet = false },
        progressiveBlur = true,
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(innerPadding)
                    .padding(vertical = 8.dp),
        ) {
            defaultEntries.forEach { entry ->
                key(entry) {
                    EntrySwitch(
                        entry = entry,
                        viewModel = viewModel,
                        checked = entryEnabled(entry),
                        onCheckedChange = onEntryEnabledChange,
                    )
                }
            }
        }
    }

    // 手动黑名单底部抽屉
    AppBottomSheet(
        show = showCustomSheet,
        title = "手动黑名单",
        onDismissRequest = { showCustomSheet = false },
        progressiveBlur = true,
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(innerPadding)
                    .padding(vertical = 8.dp),
        ) {
            manualEntries.forEach { entry ->
                key(entry) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        EntrySwitch(
                            entry = entry,
                            viewModel = viewModel,
                            checked = entryEnabled(entry),
                            onCheckedChange = onEntryEnabledChange,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { onRemoveEntry(entry) },
                        ) {
                            Text("删除", color = MiuixTheme.colorScheme.onBackground)
                        }
                    }
                }
            }
        }
    }
}

/**
 * 条目开关行：图标按包名异步加载，缺失时回落到 apk 文件图标。
 *
 * @param entry 条目。
 * @param viewModel 图标来源。
 * @param checked 开关状态。
 * @param onCheckedChange 开关回调，null 时开关不可切换。
 * @param modifier 应用到偏好项的修饰符。
 */
@Composable
private fun EntrySwitch(
    entry: FilterEntryItem,
    viewModel: AppIconViewModel,
    checked: Boolean,
    onCheckedChange: ((FilterEntryItem, Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var iconBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(entry) {
        if (entry.packageName.isNotBlank() && iconBitmap == null) {
            viewModel.loadIcon(entry.packageName) { icon ->
                iconBitmap = icon
            }
        }
    }
    SwitchPreference(
        title = entryLabel(entry),
        startAction = {
            if (entry.packageName.isNotBlank()) {
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap!!,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                } else {
                    FileTypeIcon(type = FileTypeResolver.APK, iconSize = 24.dp)
                }
            }
        },
        checked = checked,
        onCheckedChange = { enabled -> onCheckedChange?.invoke(entry, enabled) },
        modifier = modifier,
    )
}

private fun entryLabel(item: FilterEntryItem): String =
    buildString {
        if (item.keyword.isNotBlank()) {
            append(item.keyword)
            if (item.packageName.isNotBlank()) append(" / ")
        }
        if (item.packageName.isNotBlank()) append(item.packageName)
    }
