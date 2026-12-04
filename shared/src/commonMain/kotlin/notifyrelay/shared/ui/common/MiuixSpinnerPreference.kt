package notifyrelay.shared.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import notifyrelay.shared.ui.common.glass.AppDropdownPreference

/**
 * miuix 下拉偏好的兼容封装层。
 *
 * miuix 0.9.1 起 Spinner 系列（SpinnerEntry 等）已废弃并迁移至 Dropdown 系列。
 * 内部转发到 [notifyrelay.shared.ui.common.glass.AppDropdownPreference]，业务调用方无需感知具体实现。
 */
@Composable
fun MiuixSpinnerPreference(
    title: String,
    items: List<String>,
    selectedIndex: Int,
    modifier: Modifier = Modifier,
    summary: String? = null,
    onSelectedIndexChange: ((Int) -> Unit)? = null,
) {
    AppDropdownPreference(
        title = title,
        items = items,
        selectedIndex = selectedIndex,
        modifier = modifier,
        summary = summary,
        onSelectedIndexChange = onSelectedIndexChange ?: {},
    )
}
