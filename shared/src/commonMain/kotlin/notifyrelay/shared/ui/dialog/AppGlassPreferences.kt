package notifyrelay.shared.ui.dialog

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import notifyrelay.shared.ui.common.LocalGlassBackdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference

/**
 * 按玻璃开关分流的下拉偏好。
 *
 * 宿主提供了采样源（玻璃渲染开启）时用 [GlassDropdownPreference]，否则用
 * [WindowDropdownPreference]。两者选项、选中索引与回调语义一致。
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
    val backdrop = LocalGlassBackdrop.current
    if (backdrop != null) {
        GlassDropdownPreference(
            onSelectedIndexChange = onSelectedIndexChange,
            items = items,
            selectedIndex = selectedIndex,
            title = title,
            backdrop = backdrop,
            modifier = modifier,
            summary = summary,
        )
        return
    }

    WindowDropdownPreference(
        title = title,
        items = items,
        selectedIndex = selectedIndex,
        modifier = modifier,
        summary = summary,
        onSelectedIndexChange = onSelectedIndexChange,
    )
}
