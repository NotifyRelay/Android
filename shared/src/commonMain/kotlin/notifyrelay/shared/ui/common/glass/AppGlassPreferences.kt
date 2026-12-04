package notifyrelay.shared.ui.common.glass

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference

/**
 * 下拉偏好。
 *
 * 玻璃开关开启时用 [GlassDropdownPreference]，其弹窗读取页面采样源并排除 popup host，
 * 符合 guide 的取景约束；关闭时用普通 [WindowDropdownPreference]。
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
        WindowDropdownPreference(
            title = title,
            items = items,
            selectedIndex = selectedIndex,
            modifier = modifier,
            summary = summary,
            onSelectedIndexChange = onSelectedIndexChange,
        )
    }
}
