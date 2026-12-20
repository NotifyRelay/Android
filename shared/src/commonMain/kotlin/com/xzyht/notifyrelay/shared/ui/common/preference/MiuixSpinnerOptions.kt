package com.xzyht.notifyrelay.shared.ui.common.preference

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.basic.DropdownDefaults
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.preference.OverlaySpinnerPreference

/** 下拉选项：图标、标题与副标题。 */
data class MiuixSpinnerOption(
    val icon: (@Composable (Modifier) -> Unit)? = null,
    val title: String? = null,
    val summary: String? = null,
)

/**
 * 下拉偏好。
 *
 * miuix 0.9.1 起 Spinner 系列迁移至 Dropdown 系列，本封装隔离该差异：
 * 升级 miuix 时只需改本文件。
 */
@Composable
fun MiuixSpinnerPreference(
    title: String,
    options: List<MiuixSpinnerOption>,
    selectedIndex: Int,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    onSelectedIndexChange: ((Int) -> Unit)? = null,
) {
    OverlaySpinnerPreference(
        title = title,
        items = options.map { DropdownItem(text = it.title.orEmpty(), icon = it.icon, summary = it.summary) },
        selectedIndex = selectedIndex,
        modifier = modifier,
        summary = summary,
        enabled = enabled,
        onSelectedIndexChange = onSelectedIndexChange,
    )
}

/** 下拉选项行，供自绘弹窗复用。 */
@Composable
fun MiuixSpinnerItem(
    option: MiuixSpinnerOption,
    entryCount: Int,
    isSelected: Boolean,
    index: Int,
    dialogMode: Boolean = false,
    onSelectedIndexChange: (Int) -> Unit,
) {
    DropdownImpl(
        item = DropdownItem(text = option.title.orEmpty(), icon = option.icon, summary = option.summary),
        optionSize = entryCount,
        isSelected = isSelected,
        index = index,
        dropdownColors = DropdownDefaults.dropdownColors(),
        dialogMode = dialogMode,
        onSelectedIndexChange = onSelectedIndexChange,
    )
}
