package notifyrelay.shared.ui.dialog

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference

/**
 * 下拉偏好。
 *
 * 浮层不做玻璃采样：采样层只服务底栏，页面内容与浮层一律不取景，
 * 避免被录制的子树在同一次绘制里读取自身。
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
    WindowDropdownPreference(
        title = title,
        items = items,
        selectedIndex = selectedIndex,
        modifier = modifier,
        summary = summary,
        onSelectedIndexChange = onSelectedIndexChange,
    )
}
