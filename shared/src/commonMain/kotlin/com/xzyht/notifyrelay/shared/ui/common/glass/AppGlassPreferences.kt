package com.xzyht.notifyrelay.shared.ui.common.glass

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference

/**
 * 下拉偏好。
 *
 * 玻璃开关开启时用 [GlassDropdownPreference]，其弹窗读取页面采样源并排除 popup host，
 * 符合 guide 的取景约束；关闭时用普通 [OverlayDropdownPreference]。两者都属 overlay 系，
 * 依赖 Scaffold 提供的 popup host 承载：调用必须位于 Scaffold 内，否则弹窗内容不渲染。
 *
 * @param title 标题。
 * @param items 选项文本。
 * @param selectedIndex 当前选中项索引。
 * @param modifier 应用于整行的修饰符。
 * @param summary 副标题；null 表示不显示。
 * @param onSelectedIndexChange 选中项变化时的回调。
 */
@Composable
fun AppDropdownPreference(
    title: String,
    items: List<String>,
    selectedIndex: Int,
    modifier: Modifier = Modifier,
    summary: String? = null,
    onSelectedIndexChange: (Int) -> Unit,
) {
    if (AppGlass.LocalEnabled.current) {
        GlassDropdownPreference(
            title = title,
            items = items,
            selectedIndex = selectedIndex,
            onSelectedIndexChange = onSelectedIndexChange,
            backdrop = AppGlass.LocalBackdrop.current,
            modifier = modifier,
            summary = summary,
        )
    } else {
        OverlayDropdownPreference(
            title = title,
            items = items,
            selectedIndex = selectedIndex,
            modifier = modifier,
            summary = summary,
            onSelectedIndexChange = onSelectedIndexChange,
        )
    }
}

/**
 * 下拉偏好：选项各自带回调。
 *
 * 普通形态直接透传 [DropdownEntry]，每项的独立回调由 miuix 触发。玻璃形态的
 * [GlassDropdownPreference] 只接受文本选项与选中回调，本封装把选项文本与选中回调映射过去：
 * 选中项时调用该项自身的回调，未选中项时不触发任何回调。
 *
 * @param title 标题。
 * @param entry 选项分组。
 * @param selectedIndex 当前选中项索引；超出范围表示无选中项。
 * @param modifier 应用于整行的修饰符。
 * @param summary 副标题；null 表示不显示。
 */
@Composable
fun AppDropdownPreference(
    title: String,
    entry: DropdownEntry,
    selectedIndex: Int,
    modifier: Modifier = Modifier,
    summary: String? = null,
) {
    if (AppGlass.LocalEnabled.current) {
        GlassDropdownPreference(
            title = title,
            items = entry.items.map { it.text },
            selectedIndex = selectedIndex,
            onSelectedIndexChange = { index ->
                entry.items
                    .getOrNull(index)
                    ?.onClick
                    ?.invoke()
            },
            backdrop = AppGlass.LocalBackdrop.current,
            modifier = modifier,
            summary = summary,
        )
    } else {
        OverlayDropdownPreference(
            title = title,
            entry = entry,
            modifier = modifier,
            summary = summary,
        )
    }
}
